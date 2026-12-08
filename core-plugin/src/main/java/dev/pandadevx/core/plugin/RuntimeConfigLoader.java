package dev.pandadevx.core.plugin;

import dev.pandadevx.core.platform.PackDeliverySettings;
import dev.pandadevx.core.runtime.RuntimeSettings;
import java.io.File;
import java.io.IOException;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

final class RuntimeConfigLoader {
    private static final String CAPACITY_KEY = "worker.queue-capacity";
    private static final String PACK_SECTION = "pack";
    private static final String PACK_ENABLED_KEY = "pack.enabled";
    private static final String PACK_URL_KEY = "pack.url";
    private static final String PACK_PROMPT_KEY = "pack.prompt";
    private static final String PACK_REQUIRED_KEY = "pack.required";

    private RuntimeConfigLoader() {
    }

    static RuntimeSettings load(File file) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException | RuntimeException failure) {
            throw new IllegalStateException("Cannot load " + file + ": " + failure.getMessage(), failure);
        }

        Object value = yaml.get(CAPACITY_KEY);
        if (!(value instanceof Integer capacity)) {
            throw new IllegalArgumentException(file + ": " + CAPACITY_KEY + " must be a YAML integer from 1 to 4096");
        }
        PackDeliverySettings pack = loadPackSettings(file, yaml);
        try {
            return new RuntimeSettings(capacity, pack);
        } catch (IllegalArgumentException failure) {
            throw new IllegalArgumentException(file + ": " + CAPACITY_KEY + ": " + failure.getMessage(), failure);
        }
    }

    private static PackDeliverySettings loadPackSettings(File file, YamlConfiguration yaml) {
        if (!yaml.contains(PACK_SECTION)) {
            return PackDeliverySettings.DISABLED;
        }
        Object rawSection = yaml.get(PACK_SECTION);
        if (!(rawSection instanceof ConfigurationSection section)) {
            throw new IllegalArgumentException(file + ": " + PACK_SECTION + " must be a YAML mapping");
        }

        Object rawEnabled = section.get("enabled");
        if (!(rawEnabled instanceof Boolean enabled)) {
            throw new IllegalArgumentException(file + ": " + PACK_ENABLED_KEY + " must be a YAML boolean");
        }

        boolean required = false;
        if (section.contains("required")) {
            Object rawRequired = section.get("required");
            if (!(rawRequired instanceof Boolean parsedRequired)) {
                throw new IllegalArgumentException(file + ": " + PACK_REQUIRED_KEY + " must be a YAML boolean");
            }
            required = parsedRequired;
        }

        String url = readOptionalString(file, section, "url", PACK_URL_KEY);
        String prompt = readOptionalString(file, section, "prompt", PACK_PROMPT_KEY);
        try {
            return new PackDeliverySettings(enabled, url, prompt, required);
        } catch (IllegalArgumentException failure) {
            throw new IllegalArgumentException(file + ": " + PACK_URL_KEY + ": " + failure.getMessage(), failure);
        }
    }

    private static String readOptionalString(File file, ConfigurationSection section, String key, String fullKey) {
        if (!section.contains(key)) {
            return "";
        }
        Object raw = section.get(key);
        if (raw == null) {
            return "";
        }
        if (!(raw instanceof String text)) {
            throw new IllegalArgumentException(file + ": " + fullKey + " must be a YAML string");
        }
        return text;
    }
}
