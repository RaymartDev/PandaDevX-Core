package dev.pandadevx.core.runtime.minecraft.v1_21_11;

import dev.pandadevx.core.runtime.display.PlayerAttachmentGeometry;
import org.bukkit.entity.Player;

/** Player passenger mount dimensions for Minecraft 1.21.11. */
public final class PlayerAttachments implements PlayerAttachmentGeometry {
    @Override
    public double passengerHeight(Player player) {
        // A player mounts an ItemDisplay at the player's current dimensions height in 1.21.11.
        return player.getHeight();
    }
}
