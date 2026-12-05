package dev.pandadevx.core.api;

import java.util.Objects;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.plugin.Plugin;

/** Packet-only vanilla item displays attached to a player. All operations run on the Bukkit server thread. */
public interface VirtualDisplayService {
    /** The scope closes automatically when its owner is disabled. */
    Scope openScope(Plugin owner);

    /** Transport used by a pose-aware attachment. */
    enum AttachmentRenderer {
        MOVEMENT, PASSENGER
    }

    /** A fixed billboard with a uniform scale and offsets from the subject's feet in blocks. */
    record Appearance(Material item, float scale, double height, double behind) {
        @SuppressWarnings("deprecation") // Shared by the pinned Paper and Spigot Material APIs.
        public Appearance {
            Objects.requireNonNull(item, "item");
            if (item.isLegacy() || !item.isItem() || item.isAir()) {
                throw new IllegalArgumentException("Display item must be a vanilla item: " + item);
            }
            if (!Float.isFinite(scale) || scale <= 0) {
                throw new IllegalArgumentException("Display scale must be finite and positive");
            }
            if (!Double.isFinite(height) || !Double.isFinite(behind)) {
                throw new IllegalArgumentException("Display offsets must be finite");
            }
        }
    }

    interface Scope extends AutoCloseable {
        /** Create a logical display with no eligible viewers. */
        Display create(UUID subjectId, Appearance appearance);

        /** Create a pose-aware attachment with no eligible viewers. */
        Display createAttachment(UUID subjectId, Appearance appearance, AttachmentRenderer renderer);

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
