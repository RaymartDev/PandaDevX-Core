package dev.pandadevx.core.runtime.asset;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Fixed spacing glyphs emitted into {@code pandacore:default} by the pack compiler.
 * Codepoints sit in {@code U+F800..U+F8FF}, outside the glyph allocator range.
 * Negative advances use {@code U+F800 + n} and positive advances {@code U+F810 + n} for {@code 2^n} pixels.
 */
public final class SpacingGlyphs {
    public static final int NEGATIVE_BASE = 0xF800;
    public static final int POSITIVE_BASE = 0xF810;
    public static final int STEPS = 11;

    private static final Map<Integer, Integer> ADVANCES = buildAdvances();

    private SpacingGlyphs() {}

    /** Codepoint to horizontal advance in pixels, in ascending codepoint order. */
    public static Map<Integer, Integer> advancesByCodepoint() {
        return ADVANCES;
    }

    private static Map<Integer, Integer> buildAdvances() {
        Map<Integer, Integer> advances = new LinkedHashMap<>();
        for (int step = 0; step < STEPS; step++) {
            advances.put(NEGATIVE_BASE + step, -(1 << step));
        }
        for (int step = 0; step < STEPS; step++) {
            advances.put(POSITIVE_BASE + step, 1 << step);
        }
        return Collections.unmodifiableMap(advances);
    }
}
