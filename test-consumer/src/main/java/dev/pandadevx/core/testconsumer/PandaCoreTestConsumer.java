package dev.pandadevx.core.testconsumer;

import dev.pandadevx.core.api.PandaCore;
import java.util.Arrays;
import java.util.Map;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.ServicesManager;
import org.bukkit.plugin.java.JavaPlugin;

/** Dependent plugin for the Sprint 2 server checks. */
public final class PandaCoreTestConsumer extends JavaPlugin {
    private PandaCore core;

    @Override
    public void onEnable() {
        PluginManager plugins = getServer().getPluginManager();
        ServicesManager services = getServer().getServicesManager();
        // Spigot can call onEnable after a dependency disabled itself during startup.
        core = services.load(PandaCore.class);
        if (!plugins.isPluginEnabled("PandaCore") || core == null) {
            getLogger().severe("PandaCore service unavailable");
            plugins.disablePlugin(this);
            return;
        }
        int providers = services.getRegistrations(PandaCore.class).size();
        if (providers != 1) {
            getLogger().severe("Expected one PandaCore service provider, found " + providers);
            plugins.disablePlugin(this);
            return;
        }
        getLogger().info("Acquired the PandaCore service from its sole provider");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            return false;
        }
        switch (args[0]) {
            case "text" -> {
                if (sender instanceof Player player) {
                    String input = args.length == 1 ? "<red>literal</red>"
                            : String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                    core.text().send(player, "<#34c9a5><bold>PandaCore</bold></#34c9a5> <gray><input></gray>",
                            Map.of("input", input));
                } else {
                    sender.sendMessage("Run this check in game to see the styled message.");
                }
                return true;
            }
            case "identity" -> {
                new ItemIdentitySmokeCheck(this, core.itemIdentity()).run();
                sender.sendMessage("Item identity smoke check passed");
                return true;
            }
            default -> {
                if (args.length != 1 || !SchedulerSmokeCheck.supports(args[0])) {
                    return false;
                }
                new SchedulerSmokeCheck(this, core.scheduler()).start(args[0]);
                return true;
            }
        }
    }
}
