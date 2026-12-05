package dev.pandadevx.core.plugin;

import dev.pandadevx.core.api.PandaCore;
import dev.pandadevx.core.runtime.PandaCoreRuntime;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.ServicesManager;
import org.bukkit.plugin.java.JavaPlugin;

/** Bukkit entry point for PandaCore. */
public final class PandaCorePlugin extends JavaPlugin {
    private PandaCoreRuntime runtime;

    @Override
    public void onEnable() {
        runtime = new PandaCoreRuntime();
        try {
            checkPacketEvents();
            ServicesManager services = getServer().getServicesManager();
            PandaCore provider = runtime;
            runtime.start(onClose -> {
                // Registration can notify listeners before it returns.
                onClose.accept(() -> services.unregister(PandaCore.class, provider));
                services.register(PandaCore.class, provider, this, ServicePriority.Normal);
            });
        } catch (RuntimeException | Error failure) {
            getServer().getPluginManager().disablePlugin(this);
            throw failure;
        }
    }

    @Override
    public void onDisable() {
        if (runtime != null) {
            runtime.close();
        }
    }

    private void checkPacketEvents() {
        String supported;
        try (InputStream input = getResource("packetevents.version")) {
            if (input == null) {
                throw new IllegalStateException("Missing bundled packetevents.version");
            }
            supported = new String(input.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot read bundled packetevents.version", failure);
        }
        Plugin dependency = getServer().getPluginManager().getPlugin("packetevents");
        String detected = dependency == null ? "absent" : dependency.getDescription().getVersion();
        if (dependency == null || !dependency.isEnabled() || !supported.equals(detected)) {
            String status = dependency != null && dependency.isEnabled() ? "enabled" : "unavailable";
            throw new IllegalStateException("PacketEvents " + detected + " (" + status
                    + ") detected. PandaCore requires enabled PacketEvents " + supported);
        }
    }
}
