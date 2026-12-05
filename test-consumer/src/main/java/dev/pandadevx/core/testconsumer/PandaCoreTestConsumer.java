package dev.pandadevx.core.testconsumer;

import dev.pandadevx.core.api.PandaCore;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/** Dependent plugin for the Sprint 2 server checks. */
public final class PandaCoreTestConsumer extends JavaPlugin {
    private PandaCore core;

    @Override
    public void onEnable() {
        PluginManager plugins = getServer().getPluginManager();
        // Spigot can call onEnable after a dependency disabled itself during startup.
        core = getServer().getServicesManager().load(PandaCore.class);
        if (!plugins.isPluginEnabled("PandaCore") || core == null) {
            getLogger().severe("PandaCore service unavailable");
            plugins.disablePlugin(this);
            return;
        }
        getLogger().info("Acquired the PandaCore service");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1 || !SchedulerSmokeCheck.supports(args[0])) {
            return false;
        }
        new SchedulerSmokeCheck(this, core.scheduler()).start(args[0]);
        return true;
    }
}
