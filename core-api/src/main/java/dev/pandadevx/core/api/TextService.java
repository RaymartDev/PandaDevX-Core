package dev.pandadevx.core.api;

import java.util.Map;
import org.bukkit.entity.Player;

/** Sends styled text to players on the server thread. */
public interface TextService {
    /** Sends a trusted MiniMessage template. Placeholder values are inserted as literal text. */
    void send(Player player, String template, Map<String, String> placeholders);
}
