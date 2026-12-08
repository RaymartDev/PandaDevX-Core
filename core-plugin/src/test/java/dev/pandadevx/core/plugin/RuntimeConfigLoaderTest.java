package dev.pandadevx.core.plugin;

import dev.pandadevx.core.platform.PackDeliverySettings;
import dev.pandadevx.core.runtime.RuntimeSettings;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuntimeConfigLoaderTest {
    @TempDir
    Path folder;

    @ParameterizedTest
    @ValueSource(ints = {1, 4096})
    void acceptsInclusiveBounds(int capacity) throws IOException {
        Path file = write("worker:\n  queue-capacity: " + capacity);
        RuntimeSettings settings = RuntimeConfigLoader.load(file.toFile());
        assertEquals(capacity, settings.workerQueueCapacity());
        assertEquals(PackDeliverySettings.DISABLED, settings.pack());
    }

    @ParameterizedTest
    @ValueSource(strings = {"'16'", "1.5", "true", "null", "0", "4097", "4294967297"})
    void rejectsInvalidCapacityWithoutCoercion(String value) throws IOException {
        Path file = write("worker:\n  queue-capacity: " + value);
        var failure = assertThrows(IllegalArgumentException.class, () -> RuntimeConfigLoader.load(file.toFile()));
        assertTrue(failure.getMessage().contains("config.yml: worker.queue-capacity"));
    }

    @Test
    void malformedYamlReportsFileAndLineAndCanBeCorrected() throws IOException {
        Path file = write("worker:\n  queue-capacity: [");
        var failure = assertThrows(IllegalStateException.class, () -> RuntimeConfigLoader.load(file.toFile()));
        assertTrue(failure.getMessage().contains("config.yml"));
        assertTrue(failure.getMessage().contains("line "));
        write("worker:\n  queue-capacity: 32");
        assertEquals(32, RuntimeConfigLoader.load(file.toFile()).workerQueueCapacity());
    }

    @Test
    void loadsDisabledAndEnabledPackConfiguration() throws IOException {
        Path disabledFile = write("""
                worker:
                  queue-capacity: 128
                pack:
                  enabled: false
                  url: ""
                  prompt: ""
                  required: false
                """);
        PackDeliverySettings disabled = RuntimeConfigLoader.load(disabledFile.toFile()).pack();
        assertFalse(disabled.enabled());
        assertNull(disabled.nullablePrompt());
        assertFalse(disabled.required());

        Path enabledFile = write("""
                worker:
                  queue-capacity: 128
                pack:
                  enabled: true
                  url: "https://cdn.example.com/packs/pandacore-{sha1}.zip"
                  prompt: "Load PandaCore textures"
                  required: true
                """);
        PackDeliverySettings enabled = RuntimeConfigLoader.load(enabledFile.toFile()).pack();
        assertTrue(enabled.enabled());
        assertEquals("https://cdn.example.com/packs/pandacore-abc123.zip", enabled.resolveUrl("abc123"));
        assertEquals("Load PandaCore textures", enabled.nullablePrompt());
        assertTrue(enabled.required());
    }

    @ParameterizedTest
    @ValueSource(strings = {"'true'", "1", "null"})
    void rejectsNonBooleanPackEnabledWithoutCoercion(String value) throws IOException {
        Path file = write("worker:\n  queue-capacity: 64\npack:\n  enabled: " + value);
        var failure = assertThrows(IllegalArgumentException.class, () -> RuntimeConfigLoader.load(file.toFile()));
        assertTrue(failure.getMessage().contains("config.yml: pack.enabled"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"'false'", "0", "1.5"})
    void rejectsNonBooleanPackRequiredWithoutCoercion(String value) throws IOException {
        Path file = write("""
                worker:
                  queue-capacity: 64
                pack:
                  enabled: false
                  required: """ + " " + value);
        var failure = assertThrows(IllegalArgumentException.class, () -> RuntimeConfigLoader.load(file.toFile()));
        assertTrue(failure.getMessage().contains("config.yml: pack.required"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "\"\"",
        "\"ftp://cdn.example.com/pack.zip\"",
        "\"file:///tmp/pack.zip\"",
        "\"https:///missing-host.zip\"",
        "\"https://cdn.example.com/pack with spaces.zip\""
    })
    void rejectsInvalidPackUrlWhenEnabled(String urlValue) throws IOException {
        Path file = write("""
                worker:
                  queue-capacity: 64
                pack:
                  enabled: true
                  url: """ + " " + urlValue);
        var failure = assertThrows(IllegalArgumentException.class, () -> RuntimeConfigLoader.load(file.toFile()));
        assertTrue(failure.getMessage().contains("config.yml: pack.url"));
    }

    @Test
    void rejectsNonStringPackPromptAndNonMappingPackSection() throws IOException {
        Path badPrompt = write("""
                worker:
                  queue-capacity: 64
                pack:
                  enabled: false
                  prompt: 123
                """);
        var promptFailure = assertThrows(IllegalArgumentException.class, () -> RuntimeConfigLoader.load(badPrompt.toFile()));
        assertTrue(promptFailure.getMessage().contains("config.yml: pack.prompt"));

        Path badSection = write("worker:\n  queue-capacity: 64\npack: true");
        var sectionFailure = assertThrows(IllegalArgumentException.class, () -> RuntimeConfigLoader.load(badSection.toFile()));
        assertTrue(sectionFailure.getMessage().contains("config.yml: pack"));
    }

    private Path write(String document) throws IOException {
        return Files.writeString(folder.resolve("config.yml"), document);
    }
}
