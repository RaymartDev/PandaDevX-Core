package dev.pandadevx.core.runtime.display;

import org.bukkit.entity.Player;

/** Player geometry used to position an attachment on the server thread. */
public interface PlayerAttachmentGeometry {
    float bodyYaw(Player player);

    /** Height of the client-side ItemDisplay origin above the carrier's feet. */
    double passengerHeight(Player player);
}
