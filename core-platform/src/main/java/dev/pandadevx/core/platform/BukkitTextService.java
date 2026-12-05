package dev.pandadevx.core.platform;

import dev.pandadevx.core.api.TextService;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.md_5.bungee.chat.ComponentSerializer;
import org.bukkit.entity.Player;

public final class BukkitTextService implements TextService {
    @Override
    public void send(Player player, String template, Map<String, String> placeholders) {
        TagResolver.Builder resolver = TagResolver.builder();
        placeholders.forEach((name, value) -> resolver.resolver(Placeholder.unparsed(name, value)));
        Component message = MiniMessage.miniMessage().deserialize(template, resolver.build());
        String json = GsonComponentSerializer.gson().serialize(message);
        player.spigot().sendMessage(ComponentSerializer.deserialize(json));
    }
}
