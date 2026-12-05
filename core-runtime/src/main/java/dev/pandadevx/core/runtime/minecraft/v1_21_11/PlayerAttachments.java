package dev.pandadevx.core.runtime.minecraft.v1_21_11;

import dev.pandadevx.core.runtime.display.PlayerAttachmentGeometry;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import java.lang.reflect.Field;
import org.bukkit.entity.Player;

/** Player dimensions and torso heading for the pinned client and server. */
public final class PlayerAttachments implements PlayerAttachmentGeometry {
    private Field bodyYaw;

    @Override
    public float bodyYaw(Player player) {
        try {
            if (bodyYaw == null) {
                // Spigot uses its obfuscated field name. Paper runs with Mojang mappings.
                Class<?> playerType = SpigotReflectionUtil.ENTITY_HUMAN_CLASS;
                bodyYaw = playerType.getField(playerType.getSimpleName().equals("EntityHuman") ? "bC" : "yBodyRot");
            }
            return bodyYaw.getFloat(SpigotReflectionUtil.getNMSEntity(player));
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not read Minecraft 1.21.11 player body yaw", failure);
        }
    }

    @Override
    public double passengerHeight(Player player) {
        // A player mounts an ItemDisplay at the player's current dimensions height in 1.21.11.
        return player.getHeight();
    }
}
