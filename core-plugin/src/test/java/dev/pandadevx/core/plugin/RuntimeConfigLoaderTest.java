package dev.pandadevx.core.plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuntimeConfigLoaderTest {
    @TempDir
    Path folder;

    @ParameterizedTest
    @ValueSource(ints = {1, 4096})
    void acceptsInclusiveBounds(int capacity) throws IOException {
        Path file = write("worker:\n  queue-capacity: " + capacity);
        assertEquals(capacity, RuntimeConfigLoader.load(file.toFile()).workerQueueCapacity());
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

    private Path write(String document) throws IOException {
        return Files.writeString(folder.resolve("config.yml"), document);
    }
}
