package dev.pandadevx.core.testconsumer;

import dev.pandadevx.core.api.PandaCore;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/** Dependent plugin for the Sprint 2 server checks. */
public final class PandaCoreTestConsumer extends JavaPlugin {
    @Override
    public void onEnable() {
        PluginManager plugins = getServer().getPluginManager();
        // Spigot can call onEnable after a dependency disabled itself during startup.
        if (!plugins.isPluginEnabled("PandaCore") || getServer().getServicesManager().load(PandaCore.class) == null) {
            getLogger().severe("PandaCore service unavailable");
            plugins.disablePlugin(this);
            return;
        }
        getLogger().info("Acquired the PandaCore service");
    }
}
