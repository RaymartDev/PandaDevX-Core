package dev.pandadevx.core.api;

import java.util.Objects;
import java.util.regex.Pattern;
import org.bukkit.NamespacedKey;

/** Validates namespaced asset identifiers against malformed syntax and path traversal. */
public final class AssetKeys {
    private static final Pattern NAMESPACE_PATTERN = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern PATH_PATTERN = Pattern.compile("[a-z0-9/._-]+");

    private AssetKeys() {}

    /** Validates an existing NamespacedKey for safe resource-pack path usage. */
    public static NamespacedKey requireSafe(NamespacedKey key, String fieldName) {
        Objects.requireNonNull(fieldName, "fieldName");
        if (key == null) {
            throw new AssetValidationException(fieldName + " must not be null", fieldName);
        }
        validateParts(key.getNamespace(), key.getKey(), key.toString(), fieldName);
        return key;
    }

    /**
     * Parses a Minecraft resource location (namespace:path, or unqualified path defaulting to minecraft:)
     * and rejects malformed characters or path traversal segments.
     */
    public static NamespacedKey parseResourceLocation(String input, String fieldName) {
        Objects.requireNonNull(fieldName, "fieldName");
        if (input == null || input.isBlank()) {
            throw new AssetValidationException(fieldName + " must not be blank", fieldName);
        }
        if (input.indexOf('\\') >= 0) {
            throw new AssetValidationException(
                    "Unsafe path separator in " + fieldName + ": '" + input + "'", input);
        }
        int separator = input.indexOf(':');
        String namespace;
        String path;
        if (separator < 0) {
            namespace = NamespacedKey.MINECRAFT;
            path = input;
        } else {
            if (input.indexOf(':', separator + 1) >= 0) {
                throw new AssetValidationException(
                        "Invalid resource location in " + fieldName + ": '" + input + "'", input);
            }
            namespace = input.substring(0, separator);
            path = input.substring(separator + 1);
        }
        validateParts(namespace, path, input, fieldName);
        NamespacedKey parsed = NamespacedKey.fromString(namespace + ":" + path);
        if (parsed == null) {
            throw new AssetValidationException(
                    "Invalid resource location in " + fieldName + ": '" + input + "'", input);
        }
        return parsed;
    }

    private static void validateParts(String namespace, String path, String raw, String fieldName) {
        if (namespace.isEmpty() || !NAMESPACE_PATTERN.matcher(namespace).matches()
                || ".".equals(namespace) || "..".equals(namespace)) {
            throw new AssetValidationException(
                    "Invalid namespace in " + fieldName + ": '" + raw + "'", raw);
        }
        if (path.isEmpty() || !PATH_PATTERN.matcher(path).matches()) {
            throw new AssetValidationException(
                    "Invalid path in " + fieldName + ": '" + raw + "'", raw);
        }
        if (path.startsWith("/") || path.endsWith("/") || path.contains("//")) {
            throw new AssetValidationException(
                    "Invalid path slashes in " + fieldName + ": '" + raw + "'", raw);
        }
        String[] segments = path.split("/");
        for (String segment : segments) {
            if (".".equals(segment) || "..".equals(segment)) {
                throw new AssetValidationException(
                        "Path traversal is not allowed in " + fieldName + ": '" + raw + "'", raw);
            }
        }
    }
}
