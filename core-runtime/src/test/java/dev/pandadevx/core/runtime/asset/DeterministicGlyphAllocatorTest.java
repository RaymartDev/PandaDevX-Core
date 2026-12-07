package dev.pandadevx.core.runtime.asset;

import dev.pandadevx.core.api.AssetValidationException;
import dev.pandadevx.core.api.NamespacedKeys;
import java.util.List;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeterministicGlyphAllocatorTest {
    @Test
    void allocatesDeterministicallyRegardlessOfInputOrder() {
        DeterministicGlyphAllocator allocator = new DeterministicGlyphAllocator();
        NamespacedKey a = NamespacedKeys.parse("alpha:gui/a");
        NamespacedKey b = NamespacedKeys.parse("beta:gui/b");
        NamespacedKey c = NamespacedKeys.parse("gamma:gui/c");

        Map<NamespacedKey, Integer> first = allocator.allocate(List.of(c, a, b), Map.of());
        Map<NamespacedKey, Integer> second = allocator.allocate(List.of(b, c, a), Map.of());

        assertEquals(first, second);
        assertEquals(0xE000, first.get(a));
        assertEquals(0xE001, first.get(b));
        assertEquals(0xE002, first.get(c));
    }

    @Test
    void preservesExistingCodepointsAcrossContributorAdditionsAndRemovals() {
        DeterministicGlyphAllocator allocator = new DeterministicGlyphAllocator();
        NamespacedKey beta = NamespacedKeys.parse("beta:icon/b");
        NamespacedKey gamma = NamespacedKeys.parse("gamma:icon/c");
        NamespacedKey alpha = NamespacedKeys.parse("alpha:icon/a");
        NamespacedKey delta = NamespacedKeys.parse("delta:icon/d");

        Map<NamespacedKey, Integer> initial = allocator.allocate(List.of(beta, gamma), Map.of());
        assertEquals(0xE000, initial.get(beta));
        assertEquals(0xE001, initial.get(gamma));

        // New contributor with lexicographically earlier key must not shift existing allocations.
        Map<NamespacedKey, Integer> withAlpha = allocator.allocate(List.of(alpha, beta, gamma), initial);
        assertEquals(0xE000, withAlpha.get(beta));
        assertEquals(0xE001, withAlpha.get(gamma));
        assertEquals(0xE002, withAlpha.get(alpha));

        // Contributor beta temporarily absent; delta must not steal U+E000.
        Map<NamespacedKey, Integer> withoutBeta = allocator.allocate(List.of(alpha, gamma, delta), withAlpha);
        assertEquals(0xE000, withoutBeta.get(beta));
        assertEquals(0xE001, withoutBeta.get(gamma));
        assertEquals(0xE002, withoutBeta.get(alpha));
        assertEquals(0xE003, withoutBeta.get(delta));
    }

    @Test
    void rejectsWhenPuaPoolIsExhausted() {
        DeterministicGlyphAllocator tiny = new DeterministicGlyphAllocator(0xE000, 0xE001);
        NamespacedKey a = NamespacedKeys.parse("example:a");
        NamespacedKey b = NamespacedKeys.parse("example:b");
        NamespacedKey c = NamespacedKeys.parse("example:c");

        AssetValidationException error = assertThrows(AssetValidationException.class,
                () -> tiny.allocate(List.of(a, b, c), Map.of()));
        assertTrue(error.offendingKeys().contains("example:c"));
    }
}
