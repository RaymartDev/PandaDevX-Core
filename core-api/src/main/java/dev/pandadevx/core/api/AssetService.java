package dev.pandadevx.core.api;

import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Deterministic startup asset registry and Private Use Area glyph allocator.
 * Contributors register assets through plugin-owned scopes while the registration window is open,
 * then the registry seals before resource pack compilation.
 */
public interface AssetService {
    NamespacedKey DEFAULT_FONT = NamespacedKeys.parse("pandacore:default");
    int MIN_PUA_CODEPOINT = 0xE000;
    int MAX_PUA_CODEPOINT = 0xF7FF;

    RegistrationState registrationState();

    /** Opens a registration scope owned by the given enabled plugin while registration is open. */
    Scope openScope(Plugin owner);

    /**
     * Validates all registered assets and cross-references, allocates deterministic PUA glyph codepoints,
     * persists the glyph allocation map, and seals the registration window.
     */
    AssetSnapshot seal();

    /** Returns the immutable sealed asset snapshot, or empty if the registry has not sealed or is closed. */
    Optional<AssetSnapshot> snapshot();

    /** Returns metadata for the latest compiled resource pack revision, or empty if none is active. */
    Optional<PackInfo> activePack();

    /**
     * Returns the read-only pack delivery state for the given player UUID.
     * When delivery is disabled, no pack is active, or the player is not tracked, returns
     * {@link PackDeliveryStatus#UNAVAILABLE}.
     */
    PlayerPackState packState(UUID playerId);

    /**
     * Returns {@code true} only when pack delivery is enabled, a compiled revision is active, and the player
     * has successfully loaded that exact active revision. Consumers should fall back to vanilla visuals when
     * this returns {@code false}.
     */
    boolean hasLoadedPack(UUID playerId);

    /**
     * Explicitly delivers the active compiled resource pack revision to an online player on the server thread.
     * Returns {@code true} if the pack request was sent, or {@code false} if delivery is disabled, no compiled
     * pack is active, or the player is offline.
     */
    boolean deliverPack(Player player);

    enum RegistrationState {
        OPEN,
        SEALED,
        CLOSED
    }

    enum PackDeliveryStatus {
        UNAVAILABLE,
        PENDING,
        ACCEPTED,
        DOWNLOADED,
        LOADED,
        DECLINED,
        FAILED;

        public boolean isLoaded() {
            return this == LOADED;
        }
    }

    /** Immutable read-only summary of the active compiled resource pack revision. */
    record PackInfo(String revision, long sizeBytes, int packFormat, boolean deliveryEnabled) {
        private static final Pattern SHA1_HEX = Pattern.compile("[0-9a-f]{40}");

        public PackInfo {
            Objects.requireNonNull(revision, "revision");
            if (!SHA1_HEX.matcher(revision).matches()) {
                throw new IllegalArgumentException("Pack revision must be 40 lowercase hex characters: " + revision);
            }
            if (sizeBytes <= 0) {
                throw new IllegalArgumentException("Pack size must be positive: " + sizeBytes);
            }
            if (packFormat <= 0) {
                throw new IllegalArgumentException("Pack format must be positive: " + packFormat);
            }
        }
    }

    /** Immutable per-player resource pack delivery status tied to a specific pack revision. */
    record PlayerPackState(UUID playerId, String revision, PackDeliveryStatus status) {
        public PlayerPackState {
            Objects.requireNonNull(playerId, "playerId");
            Objects.requireNonNull(status, "status");
            if (status != PackDeliveryStatus.UNAVAILABLE && (revision == null || revision.isBlank())) {
                throw new IllegalArgumentException("Pack revision is required when status is " + status);
            }
        }

        public boolean isLoaded() {
            return status.isLoaded();
        }

        public boolean isLoaded(String expectedRevision) {
            return status.isLoaded() && expectedRevision != null && expectedRevision.equals(revision);
        }
    }

    interface Scope extends AutoCloseable {
        void registerTexture(TextureAsset texture);

        void registerModel(ModelAsset model);

        void registerGlyph(GlyphAsset glyph);

        @Override
        void close();
    }

    /** Immutable PNG texture definition identified by a safe namespaced key. */
    record TextureAsset(NamespacedKey id, byte[] pngBytes) {
        private static final byte[] PNG_SIGNATURE = new byte[] {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        };

        public TextureAsset {
            AssetKeys.requireSafe(id, "texture id");
            if (pngBytes == null || !hasPngSignature(pngBytes)) {
                throw new AssetValidationException(
                        "Texture '" + id + "' must contain valid PNG bytes", id.toString());
            }
            pngBytes = pngBytes.clone();
        }

        @Override
        public byte[] pngBytes() {
            return pngBytes.clone();
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof TextureAsset that)) {
                return false;
            }
            return id.equals(that.id) && Arrays.equals(pngBytes, that.pngBytes);
        }

        @Override
        public int hashCode() {
            int result = id.hashCode();
            result = 31 * result + Arrays.hashCode(pngBytes);
            return result;
        }

        @Override
        public String toString() {
            return "TextureAsset[id=" + id + ", bytes=" + pngBytes.length + "]";
        }

        private static boolean hasPngSignature(byte[] bytes) {
            if (bytes.length < PNG_SIGNATURE.length) {
                return false;
            }
            for (int i = 0; i < PNG_SIGNATURE.length; i++) {
                if (bytes[i] != PNG_SIGNATURE[i]) {
                    return false;
                }
            }
            return true;
        }
    }

    /** Immutable Minecraft model JSON definition identified by a safe namespaced key. */
    record ModelAsset(NamespacedKey id, String modelJson) {
        public ModelAsset {
            AssetKeys.requireSafe(id, "model id");
            if (modelJson == null || modelJson.isBlank()) {
                throw new AssetValidationException(
                        "Model '" + id + "' must contain non-blank JSON", id.toString());
            }
        }
    }

    /** Immutable bitmap font glyph definition referencing a PNG texture. */
    record GlyphAsset(NamespacedKey id, NamespacedKey textureId, NamespacedKey font, int ascent, int height) {
        public GlyphAsset(NamespacedKey id, NamespacedKey textureId, int ascent, int height) {
            this(id, textureId, DEFAULT_FONT, ascent, height);
        }

        public GlyphAsset {
            AssetKeys.requireSafe(id, "glyph id");
            AssetKeys.requireSafe(textureId, "glyph textureId");
            AssetKeys.requireSafe(font, "glyph font");
            if (height <= 0) {
                throw new AssetValidationException(
                        "Glyph '" + id + "' height must be positive, got " + height, id.toString());
            }
            if (ascent > height) {
                throw new AssetValidationException(
                        "Glyph '" + id + "' ascent (" + ascent + ") must not exceed height (" + height + ")",
                        id.toString());
            }
        }
    }

    /** Sealed bitmap glyph paired with its deterministically allocated Private Use Area codepoint. */
    record AllocatedGlyph(GlyphAsset asset, int codepoint) {
        public AllocatedGlyph {
            Objects.requireNonNull(asset, "asset");
            if (codepoint < MIN_PUA_CODEPOINT || codepoint > MAX_PUA_CODEPOINT) {
                throw new AssetValidationException(
                        "Allocated codepoint for glyph '" + asset.id() + "' is outside PUA range: "
                                + String.format(Locale.ROOT, "U+%04X", codepoint),
                        asset.id().toString());
            }
        }

        public String character() {
            return Character.toString(codepoint);
        }

        public String unicodeEscape() {
            return String.format(Locale.ROOT, "\\u%04x", codepoint);
        }
    }

    /** Immutable, deterministically ordered snapshot of all validated assets produced on seal. */
    record AssetSnapshot(Map<NamespacedKey, TextureAsset> textures,
                         Map<NamespacedKey, ModelAsset> models,
                         Map<NamespacedKey, AllocatedGlyph> glyphs) {
        private static final Comparator<NamespacedKey> KEY_ORDER = Comparator.comparing(NamespacedKey::toString);

        public AssetSnapshot {
            textures = immutableSortedCopy(textures, "textures");
            models = immutableSortedCopy(models, "models");
            glyphs = immutableSortedCopy(glyphs, "glyphs");
        }

        public Optional<AllocatedGlyph> glyph(NamespacedKey id) {
            Objects.requireNonNull(id, "id");
            return Optional.ofNullable(glyphs.get(id));
        }

        public OptionalInt glyphCodepoint(NamespacedKey id) {
            AllocatedGlyph allocated = glyphs.get(Objects.requireNonNull(id, "id"));
            return allocated == null ? OptionalInt.empty() : OptionalInt.of(allocated.codepoint());
        }

        private static <V> Map<NamespacedKey, V> immutableSortedCopy(Map<NamespacedKey, V> source, String field) {
            Objects.requireNonNull(source, field);
            TreeMap<NamespacedKey, V> sorted = new TreeMap<>(KEY_ORDER);
            for (Map.Entry<NamespacedKey, V> entry : source.entrySet()) {
                NamespacedKey key = Objects.requireNonNull(entry.getKey(), field + " key");
                V value = Objects.requireNonNull(entry.getValue(), field + " value");
                sorted.put(key, value);
            }
            return Collections.unmodifiableMap(new LinkedHashMap<>(sorted));
        }
    }
}
