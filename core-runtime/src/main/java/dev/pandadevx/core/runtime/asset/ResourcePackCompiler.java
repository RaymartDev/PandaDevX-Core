package dev.pandadevx.core.runtime.asset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.pandadevx.core.api.AssetService;
import dev.pandadevx.core.api.AssetService.AllocatedGlyph;
import dev.pandadevx.core.api.AssetService.AssetSnapshot;
import dev.pandadevx.core.api.AssetService.GlyphAsset;
import dev.pandadevx.core.api.AssetService.ModelAsset;
import dev.pandadevx.core.api.AssetService.TextureAsset;
import dev.pandadevx.core.api.AssetValidationException;
import dev.pandadevx.core.runtime.asset.ModelReferenceExtractor.ModelReferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.bukkit.NamespacedKey;

/**
 * Compiles a sealed {@link AssetSnapshot} into a deterministic Minecraft Java resource pack ZIP.
 * Entries are sorted, stored uncompressed and carry a fixed timestamp, so identical snapshots produce
 * identical bytes and SHA-1 on any JVM. Pure and thread-safe: call it from a worker, never the server thread.
 */
public final class ResourcePackCompiler {
    static final String ARCHIVE_PREFIX = "pandacore-";
    static final String ARCHIVE_SUFFIX = ".zip";
    static final String DESCRIPTION = "PandaCore generated resource pack";

    private static final LocalDateTime ENTRY_TIME = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final Comparator<NamespacedKey> KEY_ORDER = Comparator.comparing(NamespacedKey::toString);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** In-memory pack bytes and digest before they reach disk. */
    record CompiledPack(byte[] bytes, String sha1, List<String> entries) {}

    private final ResourcePackLayout layout;

    public ResourcePackCompiler(ResourcePackLayout layout) {
        this.layout = Objects.requireNonNull(layout, "layout");
    }

    /**
     * Validates and compiles the snapshot, then writes {@code pandacore-<sha1>.zip} into the directory.
     * The archive is written to a temporary file and moved into place, so a failure leaves no partial pack.
     * An existing archive with the same revision is left untouched, so readers of a previous build are never
     * affected by a rebuild.
     */
    public PackManifest write(AssetSnapshot snapshot, Path outputDirectory) {
        Objects.requireNonNull(outputDirectory, "outputDirectory");
        CompiledPack pack = compile(snapshot);
        Path target = outputDirectory.resolve(ARCHIVE_PREFIX + pack.sha1() + ARCHIVE_SUFFIX);
        try {
            Files.createDirectories(outputDirectory);
            if (!matchesExisting(target, pack.sha1())) {
                Path temp = Files.createTempFile(outputDirectory, ARCHIVE_PREFIX, ".tmp");
                try {
                    Files.write(temp, pack.bytes());
                    try {
                        Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                    } catch (AtomicMoveNotSupportedException ignored) {
                        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (IOException | RuntimeException failure) {
                    Files.deleteIfExists(temp);
                    throw failure;
                }
            }
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot write resource pack " + target, failure);
        }
        return new PackManifest(pack.sha1(), pack.bytes().length, layout.packFormat(), pack.entries(), target);
    }

    /** Validates the snapshot and builds the archive in memory without touching disk. */
    CompiledPack compile(AssetSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        validate(snapshot);
        SortedMap<String, byte[]> entries = new TreeMap<>();
        entries.put("pack.mcmeta", json(packMetadata()));
        for (TextureAsset texture : snapshot.textures().values()) {
            entries.put(assetPath(texture.id(), "textures", ".png"), texture.pngBytes());
        }
        for (ModelAsset model : snapshot.models().values()) {
            entries.put(assetPath(model.id(), "models", ".json"), model.modelJson().getBytes(StandardCharsets.UTF_8));
            entries.put(assetPath(model.id(), "items", ".json"), json(itemDefinition(model.id())));
        }
        for (Map.Entry<NamespacedKey, JsonObject> font : fonts(snapshot).entrySet()) {
            entries.put(assetPath(font.getKey(), "font", ".json"), json(font.getValue()));
        }
        byte[] bytes = zip(entries);
        return new CompiledPack(bytes, sha1Hex(bytes), List.copyOf(entries.keySet()));
    }

    private void validate(AssetSnapshot snapshot) {
        Map<NamespacedKey, ModelReferences> models = new TreeMap<>(KEY_ORDER);
        for (Map.Entry<NamespacedKey, TextureAsset> entry : snapshot.textures().entrySet()) {
            requireOwnNamespace(entry.getKey(), "Texture");
            requireKeyMatches(entry.getKey(), entry.getValue().id(), "Texture");
            PngValidator.validate(entry.getKey(), entry.getValue().pngBytes());
        }
        for (Map.Entry<NamespacedKey, ModelAsset> entry : snapshot.models().entrySet()) {
            requireOwnNamespace(entry.getKey(), "Model");
            requireKeyMatches(entry.getKey(), entry.getValue().id(), "Model");
            models.put(entry.getKey(), ModelReferenceExtractor.extract(entry.getValue()));
        }
        List<GlyphAsset> glyphs = new ArrayList<>();
        Map<Integer, NamespacedKey> codepoints = new HashMap<>();
        for (Map.Entry<NamespacedKey, AllocatedGlyph> entry : snapshot.glyphs().entrySet()) {
            GlyphAsset glyph = entry.getValue().asset();
            requireKeyMatches(entry.getKey(), glyph.id(), "Glyph");
            requireOwnNamespace(glyph.font(), "Glyph font");
            NamespacedKey previous = codepoints.putIfAbsent(entry.getValue().codepoint(), glyph.id());
            if (previous != null) {
                throw new AssetValidationException("Glyphs '" + previous + "' and '" + glyph.id()
                        + "' share codepoint " + entry.getValue().unicodeEscape(),
                        List.of(previous.toString(), glyph.id().toString()));
            }
            glyphs.add(glyph);
        }
        AssetReferenceValidator.validate(models, snapshot.textures().keySet(), glyphs);
    }

    private JsonObject packMetadata() {
        JsonObject pack = new JsonObject();
        pack.addProperty("description", DESCRIPTION);
        pack.addProperty("pack_format", layout.packFormat());
        pack.add("min_format", formatArray(layout.minFormat()));
        pack.add("max_format", formatArray(layout.maxFormat()));
        JsonObject root = new JsonObject();
        root.add("pack", pack);
        return root;
    }

    private static JsonArray formatArray(ResourcePackLayout.PackFormatVersion version) {
        JsonArray array = new JsonArray();
        array.add(version.major());
        array.add(version.minor());
        return array;
    }

    private static JsonObject itemDefinition(NamespacedKey modelId) {
        JsonObject model = new JsonObject();
        model.addProperty("type", "minecraft:model");
        model.addProperty("model", modelId.toString());
        JsonObject root = new JsonObject();
        root.add("model", model);
        return root;
    }

    private static Map<NamespacedKey, JsonObject> fonts(AssetSnapshot snapshot) {
        Map<NamespacedKey, JsonArray> providers = new TreeMap<>(KEY_ORDER);
        providers.put(AssetService.DEFAULT_FONT, new JsonArray());
        for (AllocatedGlyph allocated : snapshot.glyphs().values()) {
            GlyphAsset glyph = allocated.asset();
            JsonObject bitmap = new JsonObject();
            bitmap.addProperty("type", "bitmap");
            bitmap.addProperty("file", glyph.textureId() + ".png");
            bitmap.addProperty("ascent", glyph.ascent());
            bitmap.addProperty("height", glyph.height());
            JsonArray chars = new JsonArray();
            chars.add(allocated.character());
            bitmap.add("chars", chars);
            providers.computeIfAbsent(glyph.font(), ignored -> new JsonArray()).add(bitmap);
        }
        JsonObject advances = new JsonObject();
        for (Map.Entry<Integer, Integer> entry : SpacingGlyphs.advancesByCodepoint().entrySet()) {
            advances.addProperty(Character.toString(entry.getKey()), entry.getValue());
        }
        JsonObject space = new JsonObject();
        space.addProperty("type", "space");
        space.add("advances", advances);
        providers.get(AssetService.DEFAULT_FONT).add(space);

        Map<NamespacedKey, JsonObject> fonts = new TreeMap<>(KEY_ORDER);
        for (Map.Entry<NamespacedKey, JsonArray> entry : providers.entrySet()) {
            JsonObject font = new JsonObject();
            font.add("providers", entry.getValue());
            fonts.put(entry.getKey(), font);
        }
        return fonts;
    }

    private static void requireOwnNamespace(NamespacedKey key, String kind) {
        if (AssetReferenceValidator.isVanilla(key)) {
            throw new AssetValidationException(kind + " '" + key
                    + "' uses the minecraft namespace and would override vanilla assets", key.toString());
        }
    }

    private static void requireKeyMatches(NamespacedKey key, NamespacedKey assetId, String kind) {
        if (!key.equals(assetId)) {
            throw new AssetValidationException(kind + " entry '" + key + "' contains asset '" + assetId + "'",
                    List.of(key.toString(), assetId.toString()));
        }
    }

    private static String assetPath(NamespacedKey key, String directory, String extension) {
        return "assets/" + key.getNamespace() + "/" + directory + "/" + key.getKey() + extension;
    }

    private static byte[] json(JsonObject object) {
        return (GSON.toJson(object) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] zip(SortedMap<String, byte[]> entries) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(buffer, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                byte[] data = entry.getValue();
                CRC32 crc = new CRC32();
                crc.update(data);
                ZipEntry zipEntry = new ZipEntry(entry.getKey());
                zipEntry.setMethod(ZipEntry.STORED);
                zipEntry.setSize(data.length);
                zipEntry.setCompressedSize(data.length);
                zipEntry.setCrc(crc.getValue());
                zipEntry.setTimeLocal(ENTRY_TIME);
                zip.putNextEntry(zipEntry);
                zip.write(data);
                zip.closeEntry();
            }
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot build resource pack archive", failure);
        }
        return buffer.toByteArray();
    }

    private static boolean matchesExisting(Path target, String sha1) throws IOException {
        return Files.isRegularFile(target) && sha1Hex(Files.readAllBytes(target)).equals(sha1);
    }

    static String sha1Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes));
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException("SHA-1 is unavailable", failure);
        }
    }
}
