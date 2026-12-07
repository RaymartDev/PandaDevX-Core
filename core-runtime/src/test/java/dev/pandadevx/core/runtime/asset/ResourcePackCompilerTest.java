package dev.pandadevx.core.runtime.asset;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pandadevx.core.api.AssetService;
import dev.pandadevx.core.api.AssetService.AllocatedGlyph;
import dev.pandadevx.core.api.AssetService.AssetSnapshot;
import dev.pandadevx.core.api.AssetService.GlyphAsset;
import dev.pandadevx.core.api.AssetService.ModelAsset;
import dev.pandadevx.core.api.AssetService.TextureAsset;
import dev.pandadevx.core.api.AssetValidationException;
import dev.pandadevx.core.api.NamespacedKeys;
import dev.pandadevx.core.runtime.minecraft.v1_21_11.ResourcePackFormat;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourcePackCompilerTest {
    private static final NamespacedKey PACK_TEXTURE = NamespacedKeys.parse("example:item/traveler_pack");
    private static final NamespacedKey PACK_MODEL = NamespacedKeys.parse("example:item/traveler_pack");
    private static final NamespacedKey GUI_TEXTURE = NamespacedKeys.parse("example:gui/backpack");
    private static final NamespacedKey GUI_GLYPH = NamespacedKeys.parse("example:gui/backpack");

    @TempDir
    Path tempDir;

    private final ResourcePackCompiler compiler = new ResourcePackCompiler(new ResourcePackFormat());

    @Test
    void repeatedBuildsProduceIdenticalBytesAndSha1RegardlessOfInputOrder() throws IOException {
        PackManifest first = compiler.write(sampleSnapshot(false), tempDir.resolve("first"));
        PackManifest second = compiler.write(sampleSnapshot(true), tempDir.resolve("second"));

        byte[] firstBytes = Files.readAllBytes(first.archive());
        byte[] secondBytes = Files.readAllBytes(second.archive());
        assertArrayEquals(firstBytes, secondBytes);
        assertEquals(first.sha1(), second.sha1());
        assertEquals(ResourcePackCompiler.sha1Hex(firstBytes), first.sha1());
        assertEquals(firstBytes.length, first.sizeBytes());
        assertEquals("pandacore-" + first.sha1() + ".zip", first.archive().getFileName().toString());
        assertEquals(20, first.sha1Bytes().length);
    }

    @Test
    void writesPackMetadataForMinecraft12111() throws IOException {
        PackManifest manifest = compiler.write(sampleSnapshot(false), tempDir);
        JsonObject pack = readJson(manifest, "pack.mcmeta").getAsJsonObject("pack");

        assertEquals(75, pack.get("pack_format").getAsInt());
        assertEquals(List.of(75, 0), ints(pack.getAsJsonArray("min_format")));
        assertEquals(List.of(75, 0), ints(pack.getAsJsonArray("max_format")));
        assertEquals(ResourcePackCompiler.DESCRIPTION, pack.get("description").getAsString());
        assertEquals(75, manifest.packFormat());
    }

    @Test
    void writesTexturesModelsAndItemModelDefinitions() throws IOException {
        PackManifest manifest = compiler.write(sampleSnapshot(false), tempDir);
        Map<String, byte[]> entries = readEntries(manifest.archive());

        assertEquals(List.copyOf(entries.keySet()), manifest.entries());
        assertArrayEquals(png(16, 16, 0xFF3366), entries.get("assets/example/textures/item/traveler_pack.png"));
        JsonObject model = JsonParser.parseString(new String(
                entries.get("assets/example/models/item/traveler_pack.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("example:item/traveler_pack", model.getAsJsonObject("textures").get("layer0").getAsString());

        JsonObject itemModel = readJson(manifest, "assets/example/items/item/traveler_pack.json")
                .getAsJsonObject("model");
        assertEquals("minecraft:model", itemModel.get("type").getAsString());
        assertEquals("example:item/traveler_pack", itemModel.get("model").getAsString());
    }

    @Test
    void writesBitmapAndSpacingFontProviders() throws IOException {
        PackManifest manifest = compiler.write(sampleSnapshot(false), tempDir);
        JsonArray providers = readJson(manifest, "assets/pandacore/font/default.json").getAsJsonArray("providers");

        JsonObject bitmap = providers.get(0).getAsJsonObject();
        assertEquals("bitmap", bitmap.get("type").getAsString());
        assertEquals("example:gui/backpack.png", bitmap.get("file").getAsString());
        assertEquals(13, bitmap.get("ascent").getAsInt());
        assertEquals(16, bitmap.get("height").getAsInt());
        assertEquals("\uE000", bitmap.getAsJsonArray("chars").get(0).getAsString());

        JsonObject space = providers.get(1).getAsJsonObject();
        assertEquals("space", space.get("type").getAsString());
        JsonObject advances = space.getAsJsonObject("advances");
        assertEquals(SpacingGlyphs.STEPS * 2, advances.size());
        assertEquals(-1, advances.get("\uF800").getAsInt());
        assertEquals(-1024, advances.get("\uF80A").getAsInt());
        assertEquals(1, advances.get("\uF810").getAsInt());
        assertEquals(1024, advances.get("\uF81A").getAsInt());
    }

    @Test
    void groupsGlyphsIntoTheirDeclaredFont() throws IOException {
        NamespacedKey customFont = NamespacedKeys.parse("example:hud");
        Map<NamespacedKey, TextureAsset> textures = Map.of(GUI_TEXTURE, new TextureAsset(GUI_TEXTURE, png(8, 8, 1)));
        GlyphAsset glyph = new GlyphAsset(GUI_GLYPH, GUI_TEXTURE, customFont, 7, 8);
        AssetSnapshot snapshot = new AssetSnapshot(textures, Map.of(),
                Map.of(GUI_GLYPH, new AllocatedGlyph(glyph, 0xE005)));

        PackManifest manifest = compiler.write(snapshot, tempDir);
        JsonArray hud = readJson(manifest, "assets/example/font/hud.json").getAsJsonArray("providers");
        assertEquals("\uE005", hud.get(0).getAsJsonObject().getAsJsonArray("chars").get(0).getAsString());
        JsonArray defaults = readJson(manifest, "assets/pandacore/font/default.json").getAsJsonArray("providers");
        assertEquals(1, defaults.size());
        assertEquals("space", defaults.get(0).getAsJsonObject().get("type").getAsString());
    }

    @Test
    void rejectsCorruptPngWithoutLeavingFiles() throws IOException {
        byte[] corrupt = png(16, 16, 0x123456);
        corrupt[corrupt.length - 20] ^= 0x5A;
        AssetSnapshot snapshot = new AssetSnapshot(
                Map.of(PACK_TEXTURE, new TextureAsset(PACK_TEXTURE, corrupt)), Map.of(), Map.of());
        Path output = tempDir.resolve("out");

        AssetValidationException error = assertThrows(AssetValidationException.class,
                () -> compiler.write(snapshot, output));
        assertTrue(error.offendingKeys().contains(PACK_TEXTURE.toString()));
        assertNoFiles(output);
    }

    @Test
    void rejectsTruncatedPngMissingIend() throws IOException {
        byte[] full = png(4, 4, 0);
        byte[] truncated = new byte[full.length - 12];
        System.arraycopy(full, 0, truncated, 0, truncated.length);
        AssetSnapshot snapshot = new AssetSnapshot(
                Map.of(PACK_TEXTURE, new TextureAsset(PACK_TEXTURE, truncated)), Map.of(), Map.of());

        assertThrows(AssetValidationException.class, () -> compiler.write(snapshot, tempDir.resolve("out")));
        assertNoFiles(tempDir.resolve("out"));
    }

    @Test
    void rejectsIncompleteSnapshotReferencesWithoutLeavingFiles() throws IOException {
        ModelAsset model = new ModelAsset(PACK_MODEL, "{\"parent\":\"minecraft:item/generated\","
                + "\"textures\":{\"layer0\":\"example:item/missing\"}}");
        GlyphAsset glyph = new GlyphAsset(GUI_GLYPH, GUI_TEXTURE, 8, 8);
        AssetSnapshot snapshot = new AssetSnapshot(Map.of(), Map.of(PACK_MODEL, model),
                Map.of(GUI_GLYPH, new AllocatedGlyph(glyph, 0xE000)));
        Path output = tempDir.resolve("out");

        AssetValidationException error = assertThrows(AssetValidationException.class,
                () -> compiler.write(snapshot, output));
        assertTrue(error.offendingKeys().contains("example:item/missing"));
        assertTrue(error.offendingKeys().contains(GUI_TEXTURE.toString()));
        assertNoFiles(output);
    }

    @Test
    void rejectsVanillaNamespaceOverridesAndDuplicateCodepoints() {
        NamespacedKey vanilla = NamespacedKeys.parse("minecraft:item/diamond_sword");
        AssetSnapshot override = new AssetSnapshot(
                Map.of(vanilla, new TextureAsset(vanilla, png(16, 16, 0))), Map.of(), Map.of());
        assertThrows(AssetValidationException.class, () -> compiler.write(override, tempDir.resolve("a")));

        NamespacedKey other = NamespacedKeys.parse("example:gui/other");
        Map<NamespacedKey, TextureAsset> textures = Map.of(GUI_TEXTURE, new TextureAsset(GUI_TEXTURE, png(8, 8, 0)));
        Map<NamespacedKey, AllocatedGlyph> glyphs = Map.of(
                GUI_GLYPH, new AllocatedGlyph(new GlyphAsset(GUI_GLYPH, GUI_TEXTURE, 8, 8), 0xE000),
                other, new AllocatedGlyph(new GlyphAsset(other, GUI_TEXTURE, 8, 8), 0xE000));
        AssetValidationException error = assertThrows(AssetValidationException.class,
                () -> compiler.write(new AssetSnapshot(textures, Map.of(), glyphs), tempDir.resolve("b")));
        assertTrue(error.offendingKeys().contains(other.toString()));
    }

    @Test
    void rebuildWithChangedAssetsLeavesPreviousRevisionUntouched() throws IOException {
        PackManifest original = compiler.write(sampleSnapshot(false), tempDir);
        byte[] originalBytes = Files.readAllBytes(original.archive());

        NamespacedKey extra = NamespacedKeys.parse("example:item/extra");
        Map<NamespacedKey, TextureAsset> textures = new LinkedHashMap<>(sampleSnapshot(false).textures());
        textures.put(extra, new TextureAsset(extra, png(16, 16, 0x00FF00)));
        AssetSnapshot changed = new AssetSnapshot(textures, sampleSnapshot(false).models(),
                sampleSnapshot(false).glyphs());
        PackManifest rebuilt = compiler.write(changed, tempDir);

        assertNotEquals(original.sha1(), rebuilt.sha1());
        assertNotEquals(original.archive(), rebuilt.archive());
        assertArrayEquals(originalBytes, Files.readAllBytes(original.archive()));
        assertEquals(original.sha1(), ResourcePackCompiler.sha1Hex(Files.readAllBytes(original.archive())));

        long modified = Files.getLastModifiedTime(original.archive()).toMillis();
        PackManifest again = compiler.write(sampleSnapshot(false), tempDir);
        assertEquals(original, again);
        assertEquals(modified, Files.getLastModifiedTime(original.archive()).toMillis());
        try (Stream<Path> files = Files.list(tempDir)) {
            assertEquals(2, files.filter(path -> path.toString().endsWith(".zip")).count());
        }
    }

    @Test
    void emptySnapshotStillProducesValidPackWithSpacingFont() throws IOException {
        PackManifest manifest = compiler.write(new AssetSnapshot(Map.of(), Map.of(), Map.of()), tempDir);
        assertEquals(List.of("assets/pandacore/font/default.json", "pack.mcmeta"), manifest.entries());
        assertFalse(readJson(manifest, "assets/pandacore/font/default.json").getAsJsonArray("providers").isEmpty());
    }

    static AssetSnapshot sampleSnapshot(boolean reversedInsertion) {
        List<Map.Entry<NamespacedKey, TextureAsset>> textureEntries = new ArrayList<>(List.of(
                Map.entry(PACK_TEXTURE, new TextureAsset(PACK_TEXTURE, png(16, 16, 0xFF3366))),
                Map.entry(GUI_TEXTURE, new TextureAsset(GUI_TEXTURE, png(176, 16, 0x224488)))));
        if (reversedInsertion) {
            Collections.reverse(textureEntries);
        }
        Map<NamespacedKey, TextureAsset> textures = new LinkedHashMap<>();
        textureEntries.forEach(entry -> textures.put(entry.getKey(), entry.getValue()));
        ModelAsset model = new ModelAsset(PACK_MODEL, """
                {"parent":"minecraft:item/generated","textures":{"layer0":"example:item/traveler_pack"}}
                """);
        GlyphAsset glyph = new GlyphAsset(GUI_GLYPH, GUI_TEXTURE, 13, 16);
        return new AssetSnapshot(textures, Map.of(PACK_MODEL, model),
                Map.of(GUI_GLYPH, new AllocatedGlyph(glyph, AssetService.MIN_PUA_CODEPOINT)));
    }

    static byte[] png(int width, int height, int rgb) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                image.setRGB(x, y, 0xFF000000 | rgb);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", out);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        return out.toByteArray();
    }

    private static Map<String, byte[]> readEntries(Path archive) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(Files.readAllBytes(archive)))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                assertEquals(ZipEntry.STORED, entry.getMethod());
                entries.put(entry.getName(), zip.readAllBytes());
            }
        }
        return entries;
    }

    private static JsonObject readJson(PackManifest manifest, String entry) throws IOException {
        byte[] bytes = readEntries(manifest.archive()).get(entry);
        return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static List<Integer> ints(JsonArray array) {
        List<Integer> values = new ArrayList<>();
        array.forEach(element -> values.add(element.getAsInt()));
        return values;
    }

    private static void assertNoFiles(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        try (Stream<Path> files = Files.list(directory)) {
            assertEquals(0, files.count());
        }
    }
}
