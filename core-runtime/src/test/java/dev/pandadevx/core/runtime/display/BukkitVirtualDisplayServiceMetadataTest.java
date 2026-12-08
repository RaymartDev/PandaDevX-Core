package dev.pandadevx.core.runtime.display;

import dev.pandadevx.core.api.ItemService;
import dev.pandadevx.core.api.ItemService.ItemDefinition;
import dev.pandadevx.core.api.NamespacedKeys;
import dev.pandadevx.core.api.VirtualDisplayService.Appearance;
import dev.pandadevx.core.runtime.packet.DisplayUpdate;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BukkitVirtualDisplayServiceMetadataTest {
    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }
    @Test
    void usesCustomModelOnlyWhenViewerLoadedThePackAndFallsBackToVanillaOtherwise() {
        ItemDefinition backpack = ItemService.builder(
                        NamespacedKeys.parse("example:traveler_backpack"), Material.LEATHER_CHESTPLATE)
                .modelId("example:backpack/traveler")
                .build();
        Appearance appearance = Appearance.ofItem(backpack, 0.7f, 1.25, 0.38);

        DisplayUpdate loaded = BukkitVirtualDisplayService.resolveMetadata(appearance, true);
        assertEquals("minecraft:leather_chestplate", loaded.itemKey());
        assertEquals("example:backpack/traveler", loaded.itemModelKey());
        assertEquals(0.7f, loaded.scale().x());

        DisplayUpdate declined = BukkitVirtualDisplayService.resolveMetadata(appearance, false);
        assertEquals("minecraft:leather_chestplate", declined.itemKey());
        assertNull(declined.itemModelKey());
        assertEquals(0.7f, declined.scale().x());
    }

    @Test
    void alwaysAppliesVanillaMinecraftModelsRegardlessOfPackStatus() {
        NamespacedKey vanillaModel = NamespacedKeys.parse("minecraft:diamond_sword");
        Appearance appearance = new Appearance(Material.STICK, vanillaModel, 0.5f, 1.25, 0.38);

        DisplayUpdate withoutPack = BukkitVirtualDisplayService.resolveMetadata(appearance, false);
        assertEquals("minecraft:stick", withoutPack.itemKey());
        assertEquals("minecraft:diamond_sword", withoutPack.itemModelKey());
    }

    @Test
    void leavesModelNullForPlainVanillaAppearances() {
        Appearance appearance = new Appearance(Material.GOLDEN_AXE, 0.5f, 1.25, 0.38);

        DisplayUpdate resolved = BukkitVirtualDisplayService.resolveMetadata(appearance, true);
        assertEquals("minecraft:golden_axe", resolved.itemKey());
        assertNull(resolved.itemModelKey());
    }
}
