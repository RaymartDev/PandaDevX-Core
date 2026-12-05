package dev.pandadevx.core.plugin;

import dev.pandadevx.core.runtime.RuntimeSettings;
import java.io.File;
import java.io.IOException;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

final class RuntimeConfigLoader {
    private static final String CAPACITY_KEY = "worker.queue-capacity";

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
        try {
            return new RuntimeSettings(capacity);
        } catch (IllegalArgumentException failure) {
            throw new IllegalArgumentException(file + ": " + CAPACITY_KEY + ": " + failure.getMessage(), failure);
        }
    }
}
