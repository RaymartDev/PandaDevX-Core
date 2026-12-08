package dev.pandadevx.core.runtime.item;

import dev.pandadevx.core.api.AssetValidationException;
import dev.pandadevx.core.api.ItemService;
import dev.pandadevx.core.api.ItemService.ItemDefinition;
import dev.pandadevx.core.api.NamespacedKeys;
import dev.pandadevx.core.api.VirtualDisplayService.Appearance;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemDefinitionTest {
    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void buildsImmutableDefinitionWithDefensiveLoreCopy() {
        NamespacedKey id = NamespacedKeys.parse("example:traveler_backpack");
        NamespacedKey model = NamespacedKeys.parse("example:backpack/traveler");
        List<String> mutableLore = new ArrayList<>();
        mutableLore.add("Line one");

        ItemDefinition definition = ItemService.builder(id, Material.LEATHER_CHESTPLATE)
                .modelId(model)
                .displayName("Traveler's Backpack")
                .lore(mutableLore)
                .addLore("Line two")
                .unbreakable(true)
                .enchantmentGlint(true)
                .uniqueInstance(true)
                .build();

        mutableLore.add("Mutated externally");

        assertEquals(id, definition.id());
        assertEquals(Material.LEATHER_CHESTPLATE, definition.baseMaterial());
        assertEquals(Optional.of(model), definition.modelId());
        assertEquals(Optional.of("Traveler's Backpack"), definition.displayName());
        assertEquals(List.of("Line one", "Line two"), definition.lore());
        assertTrue(definition.unbreakable());
        assertEquals(Optional.of(true), definition.enchantmentGlintOverride());
        assertTrue(definition.uniqueInstance());
        assertThrows(UnsupportedOperationException.class, () -> definition.lore().add("Forbidden"));
    }

    @Test
    void rejectsInvalidBuilderInputs() {
        NamespacedKey validId = NamespacedKeys.parse("example:wand");

        assertThrows(AssetValidationException.class, () -> ItemService.builder(null, Material.STICK));
        assertThrows(NullPointerException.class, () -> ItemService.builder(validId, null));
        assertThrows(IllegalArgumentException.class, () -> ItemService.builder(validId, Material.AIR));
        assertThrows(IllegalArgumentException.class, () -> ItemService.builder(validId, Material.WATER));

        ItemDefinition.Builder builder = ItemService.builder(validId, Material.STICK);
        assertThrows(IllegalArgumentException.class, () -> builder.displayName("   "));
        assertThrows(IllegalArgumentException.class, () -> builder.modelId("missing_namespace"));
        assertThrows(AssetValidationException.class, () -> builder.modelId("example:../escape"));
        assertThrows(NullPointerException.class, () -> builder.addLore(null));
        List<String> loreWithNull = new ArrayList<>();
        loreWithNull.add("ok");
        loreWithNull.add(null);
        assertThrows(IllegalArgumentException.class, () -> builder.lore(loreWithNull));
    }

    @Test
    void createsVirtualDisplayAppearanceFromItemDefinitionAndValidatesModel() {
        NamespacedKey id = NamespacedKeys.parse("example:backpack");
        NamespacedKey model = NamespacedKeys.parse("example:backpack/traveler");
        ItemDefinition custom = ItemService.builder(id, Material.LEATHER_CHESTPLATE)
                .modelId(model)
                .build();
        ItemDefinition plain = ItemService.builder(NamespacedKeys.parse("example:plain"), Material.GOLDEN_AXE)
                .build();

        Appearance customAppearance = Appearance.ofItem(custom, 0.7f, 1.25, 0.38);
        assertEquals(Material.LEATHER_CHESTPLATE, customAppearance.item());
        assertEquals(model, customAppearance.itemModel());
        assertEquals(0.7f, customAppearance.scale());

        Appearance plainAppearance = Appearance.ofItem(plain, 0.5f, 1.25, 0.38);
        assertEquals(Material.GOLDEN_AXE, plainAppearance.item());
        assertNull(plainAppearance.itemModel());
        assertFalse(plain.uniqueInstance());

        Appearance legacyFourArg = new Appearance(Material.GOLDEN_AXE, 0.5f, 1.25, 0.38);
        assertNull(legacyFourArg.itemModel());
    }
}
