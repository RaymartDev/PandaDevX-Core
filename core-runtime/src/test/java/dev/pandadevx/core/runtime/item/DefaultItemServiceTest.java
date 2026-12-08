package dev.pandadevx.core.runtime.item;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pandadevx.core.api.ItemIdentity;
import dev.pandadevx.core.api.ItemService;
import dev.pandadevx.core.api.ItemService.ItemDefinition;
import dev.pandadevx.core.api.ItemService.Scope;
import dev.pandadevx.core.api.NamespacedKeys;
import dev.pandadevx.core.platform.BukkitItemIdentityStore;
import dev.pandadevx.core.runtime.minecraft.v1_21_11.ItemModelBinding;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultItemServiceTest {
    private static final NamespacedKey BACKPACK_ID = NamespacedKeys.parse("example:traveler_backpack");
    private static final NamespacedKey BACKPACK_MODEL = NamespacedKeys.parse("example:backpack/traveler");
    private static final NamespacedKey TOKEN_ID = NamespacedKeys.parse("example:guild_token");

    private ServerMock server;
    private Plugin core;
    private Plugin consumerA;
    private Plugin consumerB;
    private Set<UUID> packLoadedPlayers;
    private BukkitItemIdentityStore identityStore;
    private DefaultItemService service;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        core = MockBukkit.createMockPlugin("PandaCore");
        consumerA = MockBukkit.createMockPlugin("ConsumerA");
        consumerB = MockBukkit.createMockPlugin("ConsumerB");
        packLoadedPlayers = new HashSet<>();
        identityStore = new BukkitItemIdentityStore(core);
        ItemModelBinder testBinder = new PdcBackedTestModelBinder(new ItemModelBinding(),
                new NamespacedKey(core, "test-item-model"));
        service = new DefaultItemService(identityStore, testBinder, packLoadedPlayers::contains, () -> { });
        service.start(core, cleanup -> { });
    }

    @AfterEach
    void tearDown() {
        try {
            if (service != null) {
                service.close();
            }
        } finally {
            MockBukkit.unmock();
        }
    }

    @Test
    void registersDefinitionsUnderPluginScopesRejectsDuplicatesAndCleansUpOnDisable() {
        Scope scopeA = service.openScope(consumerA);
        Scope scopeB = service.openScope(consumerB);

        ItemDefinition backpack = backpackDefinition();
        scopeA.register(backpack);
        assertEquals(Optional.of(backpack), service.definition(BACKPACK_ID));
        assertEquals(1, service.definitions().size());

        IllegalArgumentException duplicate = assertThrows(IllegalArgumentException.class,
                () -> scopeB.register(backpack));
        assertTrue(duplicate.getMessage().contains(BACKPACK_ID.toString()));
        assertTrue(duplicate.getMessage().contains("ConsumerA"));

        server.getPluginManager().disablePlugin(consumerA);
        assertTrue(service.definition(BACKPACK_ID).isEmpty());
        assertThrows(IllegalStateException.class, () -> service.openScope(consumerA));

        // ConsumerB can now register the released ID cleanly.
        scopeB.register(backpack);
        assertEquals(Optional.of(backpack), service.definition(BACKPACK_ID));
        scopeB.close();
        assertTrue(service.definition(BACKPACK_ID).isEmpty());
    }

    @Test
    void isolatesDefensiveCopyTemplatesFromCallerMutations() {
        try (Scope scope = service.openScope(consumerA)) {
            scope.register(backpackDefinition());

            ItemStack first = service.createTemplate(BACKPACK_ID);
            ItemMeta meta = first.getItemMeta();
            meta.setDisplayName("Tampered Name");
            meta.setLore(List.of("Tampered Lore"));
            meta.getPersistentDataContainer().set(
                    new NamespacedKey(consumerA, "extra"), PersistentDataType.STRING, "dirty");
            first.setItemMeta(meta);
            first.setAmount(12);

            ItemStack second = service.createTemplate(BACKPACK_ID);
            assertEquals(1, second.getAmount());
            assertEquals("Traveler's Backpack", second.getItemMeta().getDisplayName());
            assertEquals(List.of("Carries adventure gear"), second.getItemMeta().getLore());
            assertEquals(Optional.of(BACKPACK_MODEL), service.boundModel(second));
            assertEquals(Optional.of(new ItemIdentity(BACKPACK_ID, Optional.empty())), service.identify(second));
            assertFalse(second.getItemMeta().getPersistentDataContainer()
                    .has(new NamespacedKey(consumerA, "extra"), PersistentDataType.STRING));
        }
    }

    @Test
    void bindsModelPreservesIdentityAcrossAnvilRenameAndHandlesUniqueInstances() {
        try (Scope scope = service.openScope(consumerA)) {
            scope.register(backpackDefinition());
            scope.register(ItemService.builder(TOKEN_ID, Material.PAPER)
                    .displayName("Guild Token")
                    .build());

            ItemStack pack1 = service.createItem(BACKPACK_ID);
            ItemStack pack2 = service.createItem(BACKPACK_ID);
            ItemIdentity id1 = service.identify(pack1).orElseThrow();
            ItemIdentity id2 = service.identify(pack2).orElseThrow();

            assertEquals(BACKPACK_ID, id1.type());
            assertTrue(id1.instanceId().isPresent());
            assertTrue(id2.instanceId().isPresent());
            assertNotEquals(id1.instanceId().get(), id2.instanceId().get());
            assertEquals(Optional.of(BACKPACK_MODEL), service.boundModel(pack1));
            assertThrows(IllegalArgumentException.class, () -> service.createItem(BACKPACK_ID, 2));

            ItemStack tokens = service.createItem(TOKEN_ID, 16);
            assertEquals(16, tokens.getAmount());
            assertEquals(Optional.of(new ItemIdentity(TOKEN_ID, Optional.empty())), service.identify(tokens));
            assertTrue(service.boundModel(tokens).isEmpty());

            // Simulate an anvil rename: display name changes, PDC identity and custom model stay intact.
            ItemMeta meta = pack1.getItemMeta();
            meta.setDisplayName("Mark's Renamed Pack");
            pack1.setItemMeta(meta);

            assertEquals(Optional.of(id1), service.identify(pack1));
            assertEquals(Optional.of(BACKPACK_MODEL), service.boundModel(pack1));
            assertTrue(service.isRegisteredItem(pack1, BACKPACK_ID));
            assertEquals(Optional.of(backpackDefinition()), service.definitionOf(pack1));
        }
    }

    @Test
    void resolvesPackAwareVanillaFallbackAndUpdatesVisualsInPlaceWithoutLosingRename() {
        UUID loadedPlayer = UUID.randomUUID();
        UUID declinedPlayer = UUID.randomUUID();
        packLoadedPlayers.add(loadedPlayer);

        try (Scope scope = service.openScope(consumerA)) {
            scope.register(backpackDefinition());

            UUID instanceId = UUID.randomUUID();
            ItemStack forLoaded = service.createItemFor(loadedPlayer, BACKPACK_ID, instanceId);
            assertEquals(Optional.of(BACKPACK_MODEL), service.boundModel(forLoaded));
            assertEquals(Optional.of(new ItemIdentity(BACKPACK_ID, Optional.of(instanceId))),
                    service.identify(forLoaded));

            ItemStack forDeclined = service.createItemFor(declinedPlayer, BACKPACK_ID, instanceId);
            assertEquals(Material.LEATHER_CHESTPLATE, forDeclined.getType());
            assertTrue(service.boundModel(forDeclined).isEmpty());
            assertEquals("Traveler's Backpack", forDeclined.getItemMeta().getDisplayName());
            assertEquals(Optional.of(new ItemIdentity(BACKPACK_ID, Optional.of(instanceId))),
                    service.identify(forDeclined));

            // Rename in anvil, then toggle visual between declined and loaded players.
            ItemMeta meta = forDeclined.getItemMeta();
            meta.setDisplayName("Renamed Fallback");
            forDeclined.setItemMeta(meta);

            assertTrue(service.applyVisualFor(forDeclined, loadedPlayer));
            assertEquals(Optional.of(BACKPACK_MODEL), service.boundModel(forDeclined));
            assertEquals("Renamed Fallback", forDeclined.getItemMeta().getDisplayName());
            assertEquals(Optional.of(new ItemIdentity(BACKPACK_ID, Optional.of(instanceId))),
                    service.identify(forDeclined));

            assertTrue(service.applyVisualFor(forDeclined, declinedPlayer));
            assertTrue(service.boundModel(forDeclined).isEmpty());
            assertEquals("Renamed Fallback", forDeclined.getItemMeta().getDisplayName());

            ItemStack ordinaryStick = new ItemStack(Material.STICK);
            assertFalse(service.applyVisualFor(ordinaryStick, loadedPlayer));
        }
    }

    @Test
    void roundTripsVersionedSerializationPreservingAnvilRenameIdentityModelAndExtraPdc() {
        try (Scope scope = service.openScope(consumerA)) {
            scope.register(backpackDefinition());

            UUID instanceId = UUID.randomUUID();
            ItemStack original = service.createItem(BACKPACK_ID, instanceId);
            NamespacedKey extraKey = new NamespacedKey(consumerA, "slot-tier");
            ItemMeta meta = original.getItemMeta();
            meta.setDisplayName("Anvil Traveler Pack");
            meta.getPersistentDataContainer().set(extraKey, PersistentDataType.INTEGER, 3);
            original.setItemMeta(meta);

            String serialized = service.serialize(original);
            JsonObject json = JsonParser.parseString(serialized).getAsJsonObject();
            assertEquals(ItemService.SERIALIZATION_SCHEMA_VERSION, json.get("schemaVersion").getAsInt());
            assertEquals(BACKPACK_ID.toString(), json.get("type").getAsString());
            assertEquals(instanceId.toString(), json.get("instanceId").getAsString());
            assertEquals(BACKPACK_MODEL.toString(), json.get("modelId").getAsString());
            assertEquals("Anvil Traveler Pack", json.get("displayName").getAsString());

            ItemStack restored = service.deserialize(serialized);
            assertEquals(Material.LEATHER_CHESTPLATE, restored.getType());
            assertEquals(1, restored.getAmount());
            assertEquals(Optional.of(new ItemIdentity(BACKPACK_ID, Optional.of(instanceId))),
                    service.identify(restored));
            assertEquals(Optional.of(BACKPACK_MODEL), service.boundModel(restored));
            assertEquals("Anvil Traveler Pack", restored.getItemMeta().getDisplayName());
            assertEquals(List.of("Carries adventure gear"), restored.getItemMeta().getLore());
            assertTrue(restored.getItemMeta().isUnbreakable());
            assertEquals(Boolean.TRUE, restored.getItemMeta().getEnchantmentGlintOverride());
            assertEquals(3, restored.getItemMeta().getPersistentDataContainer()
                    .get(extraKey, PersistentDataType.INTEGER));
        }
    }

    @Test
    void deserializesMinimalVersionedPayloadWithoutBukkitYamlAndRoundTripsVanillaItems() {
        UUID instanceId = UUID.randomUUID();
        String minimal = """
                {
                  "schemaVersion": 1,
                  "material": "minecraft:leather_chestplate",
                  "amount": 1,
                  "type": "example:traveler_backpack",
                  "instanceId": "%s",
                  "modelId": "example:backpack/traveler",
                  "displayName": "Minimal Pack",
                  "lore": ["Line A", "Line B"]
                }
                """.formatted(instanceId);

        ItemStack restored = service.deserialize(minimal);
        assertEquals(Material.LEATHER_CHESTPLATE, restored.getType());
        assertEquals(Optional.of(new ItemIdentity(BACKPACK_ID, Optional.of(instanceId))), service.identify(restored));
        assertEquals(Optional.of(BACKPACK_MODEL), service.boundModel(restored));
        assertEquals("Minimal Pack", restored.getItemMeta().getDisplayName());
        assertEquals(List.of("Line A", "Line B"), restored.getItemMeta().getLore());

        ItemStack vanilla = new ItemStack(Material.DIAMOND_SWORD, 1);
        ItemMeta vanillaMeta = vanilla.getItemMeta();
        vanillaMeta.setDisplayName("Ordinary Blade");
        vanilla.setItemMeta(vanillaMeta);
        ItemStack restoredVanilla = service.deserialize(service.serialize(vanilla));
        assertEquals(Material.DIAMOND_SWORD, restoredVanilla.getType());
        assertTrue(service.identify(restoredVanilla).isEmpty());
        assertEquals("Ordinary Blade", restoredVanilla.getItemMeta().getDisplayName());
    }

    @Test
    void rejectsMalformedSerializedPayloadsWithOffendingFieldNames() {
        expectMalformed("serialized", null);
        expectMalformed("serialized", "   ");
        expectMalformed("serialized", "{broken json");
        expectMalformed("serialized", "[]");

        expectMalformed("schemaVersion", "{\"material\":\"minecraft:stick\",\"amount\":1}");
        expectMalformed("schemaVersion", "{\"schemaVersion\":\"1\",\"material\":\"minecraft:stick\",\"amount\":1}");
        expectMalformed("schemaVersion", "{\"schemaVersion\":1.5,\"material\":\"minecraft:stick\",\"amount\":1}");
        expectMalformed("schemaVersion", "{\"schemaVersion\":99,\"material\":\"minecraft:stick\",\"amount\":1}");

        expectMalformed("material", "{\"schemaVersion\":1,\"amount\":1}");
        expectMalformed("material", "{\"schemaVersion\":1,\"material\":\"minecraft:air\",\"amount\":1}");
        expectMalformed("material", "{\"schemaVersion\":1,\"material\":\"minecraft:not_real\",\"amount\":1}");

        expectMalformed("amount", "{\"schemaVersion\":1,\"material\":\"minecraft:stick\",\"amount\":0}");
        expectMalformed("amount", "{\"schemaVersion\":1,\"material\":\"minecraft:stick\",\"amount\":\"2\"}");

        expectMalformed("type", "{\"schemaVersion\":1,\"material\":\"minecraft:stick\",\"amount\":1,\"type\":\"bad\"}");
        expectMalformed("instanceId",
                "{\"schemaVersion\":1,\"material\":\"minecraft:stick\",\"amount\":1,\"instanceId\":\""
                        + UUID.randomUUID() + "\"}");
        expectMalformed("instanceId",
                "{\"schemaVersion\":1,\"material\":\"minecraft:stick\",\"amount\":1,"
                        + "\"type\":\"example:wand\",\"instanceId\":\"not-a-uuid\"}");

        expectMalformed("modelId",
                "{\"schemaVersion\":1,\"material\":\"minecraft:stick\",\"amount\":1,"
                        + "\"modelId\":\"example:../bad\"}");
        expectMalformed("lore",
                "{\"schemaVersion\":1,\"material\":\"minecraft:stick\",\"amount\":1,\"lore\":\"not-an-array\"}");
        expectMalformed("lore",
                "{\"schemaVersion\":1,\"material\":\"minecraft:stick\",\"amount\":1,\"lore\":[123]}");
        expectMalformed("bukkitYaml",
                "{\"schemaVersion\":1,\"material\":\"minecraft:stick\",\"amount\":1,\"bukkitYaml\":\"item: 42\"}");

        // Reject top-level/YAML identity disagreement.
        try (Scope scope = service.openScope(consumerA)) {
            scope.register(backpackDefinition());
            String valid = service.serialize(service.createItem(BACKPACK_ID));
            JsonObject stripped = JsonParser.parseString(valid).getAsJsonObject();
            stripped.remove("type");
            stripped.remove("instanceId");
            expectMalformed("type", stripped.toString());
        }
    }

    @Test
    void rejectsSerializingCorruptPdcIdentity() {
        ItemStack stack = new ItemStack(Material.STICK);
        ItemMeta meta = stack.getItemMeta();
        meta.getPersistentDataContainer().set(
                NamespacedKeys.parse("pandacore:item-schema"), PersistentDataType.INTEGER, 99);
        stack.setItemMeta(meta);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> service.serialize(stack));
        assertTrue(error.getMessage().contains("pandacore:item-schema"));
    }

    private void expectMalformed(String expectedField, String payload) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.deserialize(payload));
        assertTrue(error.getMessage().contains(expectedField),
                "Expected error message to contain '" + expectedField + "', got: " + error.getMessage());
    }

    private static ItemDefinition backpackDefinition() {
        return ItemService.builder(BACKPACK_ID, Material.LEATHER_CHESTPLATE)
                .modelId(BACKPACK_MODEL)
                .displayName("Traveler's Backpack")
                .lore(List.of("Carries adventure gear"))
                .unbreakable(true)
                .enchantmentGlint(true)
                .uniqueInstance(true)
                .build();
    }

    /**
     * Delegates to {@link ItemModelBinding} for validation/API invocation and mirrors the key in a test PDC slot so
     * tests are unaffected by MockBukkit 4.110.0's {@code ItemMetaMock} copy-constructor dropping {@code itemModel}.
     */
    private static final class PdcBackedTestModelBinder implements ItemModelBinder {
        private final ItemModelBinder delegate;
        private final NamespacedKey slotKey;

        private PdcBackedTestModelBinder(ItemModelBinder delegate, NamespacedKey slotKey) {
            this.delegate = delegate;
            this.slotKey = slotKey;
        }

        @Override
        public String minecraftVersion() {
            return delegate.minecraftVersion();
        }

        @Override
        public void bind(ItemStack item, NamespacedKey modelId) {
            delegate.bind(item, modelId);
            ItemMeta meta = item.getItemMeta();
            if (modelId == null) {
                meta.getPersistentDataContainer().remove(slotKey);
            } else {
                meta.getPersistentDataContainer().set(slotKey, PersistentDataType.STRING, modelId.toString());
            }
            item.setItemMeta(meta);
        }

        @Override
        public Optional<NamespacedKey> read(ItemStack item) {
            Optional<NamespacedKey> nativeModel = delegate.read(item);
            if (nativeModel.isPresent()) {
                return nativeModel;
            }
            if (!item.hasItemMeta()) {
                return Optional.empty();
            }
            String stored = item.getItemMeta().getPersistentDataContainer().get(slotKey, PersistentDataType.STRING);
            return stored == null ? Optional.empty() : Optional.of(NamespacedKeys.parse(stored));
        }
    }
}
