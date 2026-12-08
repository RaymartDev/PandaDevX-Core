package dev.pandadevx.core.platform;

import java.util.Objects;
import java.util.UUID;
import org.bukkit.entity.Player;

/** Default Bukkit implementation using additive {@link Player#addResourcePack} and {@link Player#removeResourcePack}. */
public final class BukkitPackSender implements PackSender {
    @Override
    public void addPack(Player player, UUID packId, String url, byte[] sha1, String prompt, boolean required) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(packId, "packId");
        Objects.requireNonNull(url, "url");
        Objects.requireNonNull(sha1, "sha1");
        player.addResourcePack(packId, url, sha1, prompt, required);
    }

    @Override
    public void removePack(Player player, UUID packId) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(packId, "packId");
        player.removeResourcePack(packId);
    }
}
