package dev.pandadevx.core.platform;

import java.util.UUID;
import org.bukkit.entity.Player;

/** Platform boundary for sending additive resource pack requests without replacing unrelated server packs. */
public interface PackSender {
    void addPack(Player player, UUID packId, String url, byte[] sha1, String prompt, boolean required);

    void removePack(Player player, UUID packId);
}
