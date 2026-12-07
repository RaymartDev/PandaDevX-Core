package dev.pandadevx.core.runtime.asset;

import dev.pandadevx.core.api.AssetValidationException;
import dev.pandadevx.core.api.NamespacedKeys;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonGlyphAllocationStoreTest {
    @TempDir
    Path tempDir;

    @Test
    void missingFileLoadsEmptyMap() {
        JsonGlyphAllocationStore store = new JsonGlyphAllocationStore(tempDir.resolve("missing.json"));
        assertTrue(store.load().isEmpty());
    }

    @Test
    void roundTripsSortedAllocationsWithSchemaVersion() throws IOException {
        Path file = tempDir.resolve("assets").resolve("glyph-allocations.json");
        JsonGlyphAllocationStore store = new JsonGlyphAllocationStore(file);

        Map<NamespacedKey, Integer> input = new LinkedHashMap<>();
        input.put(NamespacedKeys.parse("zeta:icon/two"), 0xE001);
        input.put(NamespacedKeys.parse("alpha:icon/one"), 0xE000);
        store.save(input);

        String raw = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(raw.contains("\"schemaVersion\": 1"));
        assertTrue(raw.indexOf("alpha:icon/one") < raw.indexOf("zeta:icon/two"));

        Map<NamespacedKey, Integer> loaded = store.load();
        assertEquals(Map.of(
                NamespacedKeys.parse("alpha:icon/one"), 0xE000,
                NamespacedKeys.parse("zeta:icon/two"), 0xE001), loaded);
    }

    @Test
    void rejectsUnsupportedSchemaVersion() throws IOException {
        Path file = tempDir.resolve("glyph-allocations.json");
        Files.writeString(file, "{\"schemaVersion\": 99, \"allocations\": {}}", StandardCharsets.UTF_8);
        JsonGlyphAllocationStore store = new JsonGlyphAllocationStore(file);

        AssetValidationException error = assertThrows(AssetValidationException.class, store::load);
        assertTrue(error.offendingKeys().contains("schemaVersion"));
    }

    @Test
    void rejectsDuplicateCodepointsAndTraversalInPersistedFile() throws IOException {
        Path duplicateFile = tempDir.resolve("dup.json");
        Files.writeString(duplicateFile, """
                {
                  "schemaVersion": 1,
                  "allocations": {
                    "alpha:icon/a": "U+E000",
                    "beta:icon/b": "U+E000"
                  }
                }
                """, StandardCharsets.UTF_8);
        assertThrows(AssetValidationException.class, () -> new JsonGlyphAllocationStore(duplicateFile).load());

        Path traversalFile = tempDir.resolve("traversal.json");
        Files.writeString(traversalFile, """
                {
                  "schemaVersion": 1,
                  "allocations": {
                    "alpha:../evil": "U+E000"
                  }
                }
                """, StandardCharsets.UTF_8);
        assertThrows(AssetValidationException.class, () -> new JsonGlyphAllocationStore(traversalFile).load());
    }
}
