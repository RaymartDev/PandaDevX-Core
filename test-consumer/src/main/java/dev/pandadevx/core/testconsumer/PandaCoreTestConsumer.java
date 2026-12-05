package dev.pandadevx.core.testconsumer;

import dev.pandadevx.core.api.PandaCore;
import dev.pandadevx.core.testconsumer.RealDisplayBaseline.Anchor;
import java.util.Arrays;
import java.util.Map;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.ServicesManager;
import org.bukkit.plugin.java.JavaPlugin;

/** Dependent plugin for the PandaCore server checks. */
public final class PandaCoreTestConsumer extends JavaPlugin {
    private PandaCore core;
    private RealDisplayBaseline displays;

    @Override
    public void onEnable() {
        PluginManager plugins = getServer().getPluginManager();
        // A server can enable the consumer after PandaCore disabled itself and unloaded its API.
        if (!plugins.isPluginEnabled("PandaCore")) {
            serviceUnavailable(plugins);
            return;
        }
        ServicesManager services = getServer().getServicesManager();
        core = services.load(PandaCore.class);
        if (core == null) {
            serviceUnavailable(plugins);
            return;
        }
        int providers = services.getRegistrations(PandaCore.class).size();
        if (providers != 1) {
            getLogger().severe("Expected one PandaCore service provider, found " + providers);
            plugins.disablePlugin(this);
            return;
        }
        displays = new RealDisplayBaseline(this);
        plugins.registerEvents(displays, this);
        getLogger().info("Acquired the PandaCore service from its sole provider");
    }

    @Override
    public void onDisable() {
        if (displays != null) {
            displays.remove();
        }
    }

    private void serviceUnavailable(PluginManager plugins) {
        getLogger().severe("PandaCore service unavailable");
        plugins.disablePlugin(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            return false;
        }
        switch (args[0]) {
            case "display" -> {
                return displayCommand(sender, args);
            }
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

    private boolean displayCommand(CommandSender sender, String[] args) {
        if (args.length == 2) {
            switch (args[1]) {
                case "remove" -> sender.sendMessage(displays.remove()
                        ? "Removed the reference ItemDisplay" : "No active reference ItemDisplay");
                case "disable" -> getServer().getPluginManager().disablePlugin(this);
                default -> {
                    return false;
                }
            }
            return true;
        }
        if (args.length != 3) {
            return false;
        }
        return switch (args[1]) {
            case "back" -> showDisplay(sender, args[2], Anchor.BACK);
            case "head" -> showDisplay(sender, args[2], Anchor.HEAD);
            case "count" -> {
                World world = getServer().getWorld(args[2]);
                if (world == null) {
                    sender.sendMessage("Unknown loaded world: " + args[2]);
                } else {
                    sender.sendMessage("Loaded ItemDisplays in " + world.getName() + ": "
                            + world.getEntitiesByClass(ItemDisplay.class).size());
                }
                yield true;
            }
            default -> false;
        };
    }

    private boolean showDisplay(CommandSender sender, String subjectName, Anchor anchor) {
        Player subject = getServer().getPlayerExact(subjectName);
        if (subject == null || subject.isDead()) {
            sender.sendMessage("No live player online named " + subjectName);
        } else if (displays.show(subject, anchor)) {
            sender.sendMessage("Created the reference ItemDisplay for " + subject.getName());
        } else {
            sender.sendMessage("Could not spawn the reference ItemDisplay for " + subject.getName());
        }
        return true;
    }
}
