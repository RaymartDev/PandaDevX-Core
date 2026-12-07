package dev.pandadevx.core.api;

import dev.pandadevx.core.api.AssetService.GlyphAsset;
import dev.pandadevx.core.api.AssetService.TextureAsset;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AssetKeysTest {
    private static final byte[] VALID_PNG = new byte[] {
        (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00
    };

    @Test
    void parsesQualifiedAndVanillaResourceLocations() {
        assertEquals(NamespacedKeys.parse("example:item/traveler_pack"),
                AssetKeys.parseResourceLocation("example:item/traveler_pack", "model"));
        assertEquals(NamespacedKeys.parse("minecraft:item/generated"),
                AssetKeys.parseResourceLocation("item/generated", "parent"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "   ",
        "example:../secret",
        "example:item/../secret",
        "example:item/..",
        "example:./item",
        "example:item/./icon",
        "example:/item/icon",
        "example:item/icon/",
        "example:item//icon",
        "example:item\\icon",
        "../secret",
        "example:a:b",
        "..:item/icon",
        ".:item/icon"
    })
    void rejectsPathTraversalAndMalformedLocations(String badLocation) {
        assertThrows(AssetValidationException.class,
                () -> AssetKeys.parseResourceLocation(badLocation, "test"));
    }

    @Test
    void rejectsTraversalInsideBukkitNamespacedKey() {
        NamespacedKey traversal = NamespacedKey.fromString("example:item/../secret");
        assertThrows(AssetValidationException.class,
                () -> AssetKeys.requireSafe(traversal, "texture id"));
    }

    @Test
    void textureAssetValidatesPngHeaderAndDefensivelyCopiesBytes() {
        NamespacedKey id = NamespacedKeys.parse("example:item/pack");
        byte[] input = VALID_PNG.clone();
        TextureAsset texture = new TextureAsset(id, input);
        input[8] = 0x7F;

        byte[] firstRead = texture.pngBytes();
        assertEquals(0x00, firstRead[8]);
        firstRead[8] = 0x55;
        assertArrayEquals(VALID_PNG, texture.pngBytes());

        assertThrows(AssetValidationException.class,
                () -> new TextureAsset(id, new byte[] {1, 2, 3, 4}));
    }

    @Test
    void glyphAssetValidatesHeightAndAscent() {
        NamespacedKey id = NamespacedKeys.parse("example:gui/menu");
        NamespacedKey texture = NamespacedKeys.parse("example:gui/menu_tex");

        assertThrows(AssetValidationException.class, () -> new GlyphAsset(id, texture, 0, 0));
        assertThrows(AssetValidationException.class, () -> new GlyphAsset(id, texture, 0, -4));
        assertThrows(AssetValidationException.class, () -> new GlyphAsset(id, texture, 10, 8));

        GlyphAsset valid = new GlyphAsset(id, texture, 8, 8);
        assertEquals(AssetService.DEFAULT_FONT, valid.font());
    }
}
