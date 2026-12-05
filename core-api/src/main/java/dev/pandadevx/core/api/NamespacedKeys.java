package dev.pandadevx.core.api;

import org.bukkit.NamespacedKey;

/** Validates explicit Bukkit namespaced identifiers. */
public final class NamespacedKeys {
    private NamespacedKeys() {}

    /** Parses a key in namespace:path form or throws IllegalArgumentException containing the input. */
    public static NamespacedKey parse(String input) {
        int separator = input == null ? -1 : input.indexOf(':');
        if (separator > 0 && separator < input.length() - 1) {
            NamespacedKey key = NamespacedKey.fromString(input);
            if (key != null && key.toString().equals(input)) {
                return key;
            }
        }
        throw new IllegalArgumentException("Invalid namespaced key '" + input + "'. Expected namespace:path");
    }
}
