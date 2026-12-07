package dev.pandadevx.core.runtime.asset;

import java.util.Map;
import org.bukkit.NamespacedKey;

/** Persistence boundary for deterministic Private Use Area glyph codepoint allocations. */
public interface GlyphAllocationStore {
    /** Loads previously persisted glyph ID to PUA codepoint allocations. */
    Map<NamespacedKey, Integer> load();

    /** Atomically persists the complete glyph ID to PUA codepoint allocation map. */
    void save(Map<NamespacedKey, Integer> allocations);
}
