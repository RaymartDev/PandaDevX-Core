package dev.pandadevx.core.runtime;

import dev.pandadevx.core.api.AssetService;
import dev.pandadevx.core.api.ItemIdentity;
import dev.pandadevx.core.api.ItemIdentityStore;
import dev.pandadevx.core.api.ItemService;
import dev.pandadevx.core.api.PandaCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PandaCoreRuntimeTest {
    private final PandaCoreRuntime runtime = new PandaCoreRuntime(new RuntimeSettings(16), owner -> {
        throw new AssertionError("Lifecycle tests do not schedule work");
    }, (player, template, placeholders) -> {
        throw new AssertionError("Lifecycle tests do not send messages");
    }, new ItemIdentityStore() {
        @Override
        public void write(ItemStack item, ItemIdentity identity) {
            throw new AssertionError("Lifecycle tests do not write item identity");
        }

        @Override
        public Optional<ItemIdentity> read(ItemStack item) {
            throw new AssertionError("Lifecycle tests do not read item identity");
        }
    }, owner -> {
        throw new AssertionError("Lifecycle tests do not open display scopes");
    }, new AssetService() {
        @Override
        public RegistrationState registrationState() {
            throw new AssertionError("Lifecycle tests do not query asset state");
        }

        @Override
        public Scope openScope(Plugin owner) {
            throw new AssertionError("Lifecycle tests do not open asset scopes");
        }

        @Override
        public AssetSnapshot seal() {
            throw new AssertionError("Lifecycle tests do not seal assets");
        }

        @Override
        public Optional<AssetSnapshot> snapshot() {
            throw new AssertionError("Lifecycle tests do not read asset snapshots");
        }

        @Override
        public Optional<PackInfo> activePack() {
            throw new AssertionError("Lifecycle tests do not query active pack");
        }

        @Override
        public PlayerPackState packState(UUID playerId) {
            throw new AssertionError("Lifecycle tests do not query pack state");
        }

        @Override
        public boolean hasLoadedPack(UUID playerId) {
            throw new AssertionError("Lifecycle tests do not query loaded pack state");
        }

        @Override
        public boolean deliverPack(Player player) {
            throw new AssertionError("Lifecycle tests do not deliver packs");
        }
    }, new ItemService() {
        @Override
        public Scope openScope(Plugin owner) {
            throw new AssertionError("Lifecycle tests do not open item scopes");
        }

        @Override
        public Optional<ItemDefinition> definition(NamespacedKey id) {
            throw new AssertionError("Lifecycle tests do not query items");
        }

        @Override
        public Map<NamespacedKey, ItemDefinition> definitions() {
            throw new AssertionError("Lifecycle tests do not list items");
        }

        @Override
        public ItemStack createTemplate(NamespacedKey id) {
            throw new AssertionError("Lifecycle tests do not create templates");
        }

        @Override
        public ItemStack createItem(NamespacedKey id) {
            throw new AssertionError("Lifecycle tests do not create items");
        }

        @Override
        public ItemStack createItem(NamespacedKey id, int amount) {
            throw new AssertionError("Lifecycle tests do not create items");
        }

        @Override
        public ItemStack createItem(NamespacedKey id, UUID instanceId) {
            throw new AssertionError("Lifecycle tests do not create items");
        }

        @Override
        public ItemStack createVanillaFallback(NamespacedKey id) {
            throw new AssertionError("Lifecycle tests do not create fallback items");
        }

        @Override
        public ItemStack createVanillaFallback(NamespacedKey id, UUID instanceId) {
            throw new AssertionError("Lifecycle tests do not create fallback items");
        }

        @Override
        public ItemStack createItemFor(UUID playerId, NamespacedKey id) {
            throw new AssertionError("Lifecycle tests do not create player items");
        }

        @Override
        public ItemStack createItemFor(UUID playerId, NamespacedKey id, UUID instanceId) {
            throw new AssertionError("Lifecycle tests do not create player items");
        }

        @Override
        public boolean applyVisualFor(ItemStack item, UUID playerId) {
            throw new AssertionError("Lifecycle tests do not apply item visuals");
        }

        @Override
        public Optional<ItemIdentity> identify(ItemStack item) {
            throw new AssertionError("Lifecycle tests do not identify items");
        }

        @Override
        public Optional<ItemDefinition> definitionOf(ItemStack item) {
            throw new AssertionError("Lifecycle tests do not inspect item definitions");
        }

        @Override
        public boolean isRegisteredItem(ItemStack item, NamespacedKey id) {
            throw new AssertionError("Lifecycle tests do not match items");
        }

        @Override
        public Optional<NamespacedKey> boundModel(ItemStack item) {
            throw new AssertionError("Lifecycle tests do not inspect item models");
        }

        @Override
        public String serialize(ItemStack item) {
            throw new AssertionError("Lifecycle tests do not serialize items");
        }

        @Override
        public ItemStack deserialize(String serialized) {
            throw new AssertionError("Lifecycle tests do not deserialize items");
        }
    });
    private final List<String> released = new ArrayList<>();
    private final AtomicReference<PandaCore> provider = new AtomicReference<>();

    @Test
    void failureWithinStageReleasesItsResourcesBeforeEarlierStages() {
        IllegalStateException startupFailure = new IllegalStateException("second stage failed");
        IllegalStateException cleanupFailure = new IllegalStateException("second cleanup failed");
        var thrown = assertThrows(IllegalStateException.class, () -> runtime.start(
                onClose -> onClose.accept(() -> released.add("first")),
                onClose -> {
                    onClose.accept(() -> {
                        released.add("second");
                        throw cleanupFailure;
                    });
                    throw startupFailure;
                },
                onClose -> provider.set(runtime)));

        runtime.close();
        runtime.close();
        assertSame(startupFailure, thrown);
        assertSame(cleanupFailure, thrown.getSuppressed()[0]);
        assertNull(provider.get());
        assertEquals(List.of("second", "first"), released);
    }

    @Test
    void failedPublicationWithdrawsPartiallyPublishedProvider() {
        assertThrows(IllegalStateException.class, () -> runtime.start(onClose -> {
            onClose.accept(() -> provider.set(null));
            provider.set(runtime);
            throw new IllegalStateException("registration failed after publication");
        }));

        assertNull(provider.get());
    }

    @Test
    void successfulShutdownWithdrawsProviderBeforeClosingResources() {
        runtime.start(onClose -> onClose.accept(() -> {
            assertNull(provider.get());
            released.add("resource");
        }), onClose -> {
            onClose.accept(() -> provider.set(null));
            provider.set(runtime);
        });

        assertSame(runtime, provider.get());
        runtime.close();
        runtime.close();
        assertEquals(List.of("resource"), released);
    }
}
