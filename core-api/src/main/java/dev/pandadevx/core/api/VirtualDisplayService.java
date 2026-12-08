package dev.pandadevx.core.api;

import dev.pandadevx.core.api.ItemService.ItemDefinition;
import java.util.Objects;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

/** Packet-only vanilla or custom-modeled item displays attached to a player. All operations run on the Bukkit server thread. */
public interface VirtualDisplayService {
    /** The scope closes automatically when its owner is disabled. */
    Scope openScope(Plugin owner);

    /** Controls whether the subject sees their own virtual attachment. */
    enum WearerVisibility {
        /** Never spawn the attachment for the wearer. Prevents all first-person view obstruction. */
        HIDDEN,
        /** Show to the wearer when standing or sneaking at level pitch; hide on steep pitch, swimming, or gliding. */
        PITCH_CULLED,
        /** Always show the attachment to the wearer when eligible. */
        ALWAYS
    }

    /**
     * A fixed billboard with a uniform scale, optional custom item model ID, and offsets from the subject's feet in
     * blocks. Viewers without the active resource pack automatically see the vanilla base {@code item} for custom
     * models.
     */
    record Appearance(Material item, NamespacedKey itemModel, float scale, double height, double behind) {
        public Appearance(Material item, float scale, double height, double behind) {
            this(item, null, scale, height, behind);
        }

        @SuppressWarnings("deprecation") // Shared by the pinned Paper and Spigot Material APIs.
        public Appearance {
            Objects.requireNonNull(item, "item");
            if (item.isLegacy() || !item.isItem() || item.isAir()) {
                throw new IllegalArgumentException("Display item must be a vanilla item: " + item);
            }
            if (itemModel != null) {
                AssetKeys.requireSafe(itemModel, "itemModel");
            }
            if (!Float.isFinite(scale) || scale <= 0) {
                throw new IllegalArgumentException("Display scale must be finite and positive");
            }
            if (!Double.isFinite(height) || !Double.isFinite(behind)) {
                throw new IllegalArgumentException("Display offsets must be finite");
            }
        }

        /** Creates a display appearance from a registered custom item definition. */
        public static Appearance ofItem(ItemDefinition definition, float scale, double height, double behind) {
            Objects.requireNonNull(definition, "definition");
            return new Appearance(definition.baseMaterial(), definition.modelId().orElse(null), scale, height, behind);
        }
    }

    interface Scope extends AutoCloseable {
        /** Create a logical display with no eligible viewers. */
        Display create(UUID subjectId, Appearance appearance);

        /** Create a pose-aware passenger attachment hidden from the wearer by default. */
        default Display createAttachment(UUID subjectId, Appearance appearance) {
            return createAttachment(subjectId, appearance, WearerVisibility.HIDDEN);
        }

        /** Create a pose-aware passenger attachment with the given wearer visibility policy. */
        Display createAttachment(UUID subjectId, Appearance appearance, WearerVisibility wearerVisibility);

        @Override
        void close();
    }

    interface Display extends AutoCloseable {
        void update(Appearance appearance);

        /** Keep eligibility across reconnect. A client entity exists only while the viewer tracks the subject. */
        void setVisible(UUID viewerId, boolean eligible);

        @Override
        void close();
    }
}
