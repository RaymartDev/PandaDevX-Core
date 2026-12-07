package dev.pandadevx.core.runtime.asset;

import dev.pandadevx.core.api.AssetService;
import dev.pandadevx.core.api.AssetValidationException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import org.bukkit.NamespacedKey;

/**
 * Allocates BMP Private Use Area codepoints deterministically.
 * Existing persisted allocations are preserved unchanged even when contributors are added or removed;
 * new glyph IDs are sorted lexicographically and assigned the lowest free codepoints.
 */
public final class DeterministicGlyphAllocator {
    private static final Comparator<NamespacedKey> KEY_ORDER = Comparator.comparing(NamespacedKey::toString);

    private final int minCodepoint;
    private final int maxCodepoint;

    public DeterministicGlyphAllocator() {
        this(AssetService.MIN_PUA_CODEPOINT, AssetService.MAX_PUA_CODEPOINT);
    }

    public DeterministicGlyphAllocator(int minCodepoint, int maxCodepoint) {
        if (minCodepoint < AssetService.MIN_PUA_CODEPOINT
                || maxCodepoint > AssetService.MAX_PUA_CODEPOINT
                || minCodepoint > maxCodepoint) {
            throw new IllegalArgumentException(
                    "Invalid PUA range: " + minCodepoint + ".." + maxCodepoint);
        }
        this.minCodepoint = minCodepoint;
        this.maxCodepoint = maxCodepoint;
    }

    /**
     * Merges newly requested glyph IDs into the existing allocation map without shifting existing codepoints.
     * Returns the full deterministically ordered allocation map (existing + newly allocated).
     */
    public Map<NamespacedKey, Integer> allocate(Collection<NamespacedKey> requestedGlyphs,
                                                Map<NamespacedKey, Integer> existingAllocations) {
        Objects.requireNonNull(requestedGlyphs, "requestedGlyphs");
        Objects.requireNonNull(existingAllocations, "existingAllocations");

        TreeMap<NamespacedKey, Integer> merged = new TreeMap<>(KEY_ORDER);
        Map<Integer, NamespacedKey> used = new HashMap<>();

        for (Map.Entry<NamespacedKey, Integer> entry : existingAllocations.entrySet()) {
            NamespacedKey key = Objects.requireNonNull(entry.getKey(), "existing key");
            Integer codepoint = entry.getValue();
            if (codepoint == null || codepoint < minCodepoint || codepoint > maxCodepoint) {
                throw new AssetValidationException(
                        "Existing glyph codepoint for '" + key + "' is outside allocator range",
                        key.toString());
            }
            NamespacedKey previous = used.putIfAbsent(codepoint, key);
            if (previous != null) {
                throw new AssetValidationException(
                        "Duplicate existing glyph codepoint " + JsonGlyphAllocationStore.formatCodepoint(codepoint)
                                + " for '" + key + "' and '" + previous + "'",
                        key.toString());
            }
            merged.put(key, codepoint);
        }

        List<NamespacedKey> unallocated = new ArrayList<>();
        for (NamespacedKey glyphId : requestedGlyphs) {
            Objects.requireNonNull(glyphId, "requested glyph id");
            if (!merged.containsKey(glyphId)) {
                unallocated.add(glyphId);
            }
        }
        unallocated.sort(KEY_ORDER);

        int cursor = minCodepoint;
        for (NamespacedKey glyphId : unallocated) {
            while (cursor <= maxCodepoint && used.containsKey(cursor)) {
                cursor++;
            }
            if (cursor > maxCodepoint) {
                throw new AssetValidationException(
                        "Private Use Area glyph pool exhausted while allocating '" + glyphId + "'",
                        glyphId.toString());
            }
            merged.put(glyphId, cursor);
            used.put(cursor, glyphId);
            cursor++;
        }

        return Collections.unmodifiableMap(new LinkedHashMap<>(merged));
    }
}
