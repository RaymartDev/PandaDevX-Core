package dev.pandadevx.core.runtime.asset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.pandadevx.core.api.AssetKeys;
import dev.pandadevx.core.api.AssetService;
import dev.pandadevx.core.api.AssetValidationException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.bukkit.NamespacedKey;

/**
 * Versioned JSON file store for deterministic glyph codepoint allocations.
 * Persists schema version 1 with deterministically sorted keys and atomic file replacement.
 */
public final class JsonGlyphAllocationStore implements GlyphAllocationStore {
    public static final int SCHEMA_VERSION = 1;

    private static final Pattern CODEPOINT_PATTERN = Pattern.compile("U\\+[0-9A-F]{4}");
    private static final Comparator<NamespacedKey> KEY_ORDER = Comparator.comparing(NamespacedKey::toString);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final Path file;

    public JsonGlyphAllocationStore(Path file) {
        this.file = Objects.requireNonNull(file, "file");
    }

    @Override
    public Map<NamespacedKey, Integer> load() {
        if (!Files.exists(file)) {
            return Map.of();
        }
        String content;
        try {
            content = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot read glyph allocation store " + file, failure);
        }
        JsonObject root = parseRoot(content);
        validateSchemaVersion(root);
        JsonElement allocationsElement = root.get("allocations");
        if (allocationsElement == null || !allocationsElement.isJsonObject()) {
            throw new AssetValidationException(
                    "Glyph allocation store " + file + " is missing object field 'allocations'",
                    "allocations");
        }
        JsonObject allocationsObject = allocationsElement.getAsJsonObject();
        TreeMap<NamespacedKey, Integer> loaded = new TreeMap<>(KEY_ORDER);
        Map<Integer, NamespacedKey> seenCodepoints = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : allocationsObject.entrySet()) {
            String rawKey = entry.getKey();
            NamespacedKey key = AssetKeys.parseResourceLocation(rawKey, "allocations." + rawKey);
            if (!key.toString().equals(rawKey)) {
                throw new AssetValidationException(
                        "Glyph allocation key must be canonical namespace:path, got '" + rawKey + "'",
                        rawKey);
            }
            int codepoint = parseCodepoint(entry.getValue(), rawKey);
            NamespacedKey previous = seenCodepoints.putIfAbsent(codepoint, key);
            if (previous != null) {
                throw new AssetValidationException(
                        "Duplicate persisted glyph codepoint " + formatCodepoint(codepoint)
                                + " for '" + key + "' and '" + previous + "'",
                        rawKey);
            }
            loaded.put(key, codepoint);
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(loaded));
    }

    @Override
    public void save(Map<NamespacedKey, Integer> allocations) {
        Objects.requireNonNull(allocations, "allocations");
        TreeMap<NamespacedKey, Integer> sorted = new TreeMap<>(KEY_ORDER);
        Map<Integer, NamespacedKey> seenCodepoints = new HashMap<>();
        for (Map.Entry<NamespacedKey, Integer> entry : allocations.entrySet()) {
            NamespacedKey key = AssetKeys.requireSafe(entry.getKey(), "allocation key");
            Integer codepoint = entry.getValue();
            if (codepoint == null || codepoint < AssetService.MIN_PUA_CODEPOINT
                    || codepoint > AssetService.MAX_PUA_CODEPOINT) {
                throw new AssetValidationException(
                        "Cannot persist out-of-range glyph codepoint for '" + key + "': " + codepoint,
                        key.toString());
            }
            NamespacedKey previous = seenCodepoints.putIfAbsent(codepoint, key);
            if (previous != null) {
                throw new AssetValidationException(
                        "Duplicate glyph codepoint " + formatCodepoint(codepoint)
                                + " for '" + key + "' and '" + previous + "'",
                        key.toString());
            }
            sorted.put(key, codepoint);
        }

        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        JsonObject entries = new JsonObject();
        for (Map.Entry<NamespacedKey, Integer> entry : sorted.entrySet()) {
            entries.addProperty(entry.getKey().toString(), formatCodepoint(entry.getValue()));
        }
        root.add("allocations", entries);
        String json = GSON.toJson(root) + "\n";

        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path temp = Files.createTempFile(parent, file.getFileName().toString() + ".", ".tmp");
            try {
                Files.writeString(temp, json, StandardCharsets.UTF_8);
                try {
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException | RuntimeException failure) {
                Files.deleteIfExists(temp);
                throw failure;
            }
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot write glyph allocation store " + file, failure);
        }
    }

    private JsonObject parseRoot(String content) {
        try {
            JsonElement parsed = JsonParser.parseString(content);
            if (!parsed.isJsonObject()) {
                throw new AssetValidationException(
                        "Glyph allocation store " + file + " must contain a JSON object", "schemaVersion");
            }
            return parsed.getAsJsonObject();
        } catch (JsonParseException failure) {
            throw new AssetValidationException(
                    "Malformed JSON in glyph allocation store " + file + ": " + failure.getMessage(),
                    "glyph-allocations.json");
        }
    }

    private void validateSchemaVersion(JsonObject root) {
        JsonElement version = root.get("schemaVersion");
        if (version == null || !version.isJsonPrimitive() || !version.getAsJsonPrimitive().isNumber()) {
            throw new AssetValidationException(
                    "Glyph allocation store " + file + " is missing integer field 'schemaVersion'",
                    "schemaVersion");
        }
        int parsedVersion;
        try {
            parsedVersion = version.getAsInt();
        } catch (NumberFormatException failure) {
            throw new AssetValidationException(
                    "Glyph allocation store " + file + " has non-integer 'schemaVersion'",
                    "schemaVersion");
        }
        if (parsedVersion != SCHEMA_VERSION) {
            throw new AssetValidationException(
                    "Unsupported glyph allocation schemaVersion " + parsedVersion + " in " + file
                            + " (expected " + SCHEMA_VERSION + ")",
                    "schemaVersion");
        }
    }

    private int parseCodepoint(JsonElement element, String key) {
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
            throw new AssetValidationException(
                    "Glyph allocation for '" + key + "' must be a U+XXXX string", key);
        }
        String text = element.getAsString();
        if (!CODEPOINT_PATTERN.matcher(text).matches()) {
            throw new AssetValidationException(
                    "Invalid glyph codepoint format for '" + key + "': '" + text + "'", key);
        }
        int codepoint = Integer.parseInt(text.substring(2), 16);
        if (codepoint < AssetService.MIN_PUA_CODEPOINT || codepoint > AssetService.MAX_PUA_CODEPOINT) {
            throw new AssetValidationException(
                    "Persisted glyph codepoint for '" + key + "' is outside PUA range: " + text, key);
        }
        return codepoint;
    }

    static String formatCodepoint(int codepoint) {
        return String.format(Locale.ROOT, "U+%04X", codepoint);
    }
}
