package dev.pandadevx.core.plugin;

import dev.pandadevx.core.api.PandaCore;
import dev.pandadevx.core.platform.BukkitItemIdentityStore;
import dev.pandadevx.core.platform.BukkitPackDeliveryService;
import dev.pandadevx.core.platform.BukkitSchedulerService;
import dev.pandadevx.core.platform.BukkitTextService;
import dev.pandadevx.core.runtime.PandaCoreRuntime;
import dev.pandadevx.core.runtime.RuntimeSettings;
import dev.pandadevx.core.runtime.asset.DefaultAssetService;
import dev.pandadevx.core.runtime.asset.JsonGlyphAllocationStore;
import dev.pandadevx.core.runtime.asset.PackBuildService;
import dev.pandadevx.core.runtime.asset.PackManifest;
import dev.pandadevx.core.runtime.asset.ResourcePackCompiler;
import dev.pandadevx.core.runtime.display.BukkitVirtualDisplayService;
import dev.pandadevx.core.runtime.item.DefaultItemService;
import dev.pandadevx.core.runtime.minecraft.MinecraftVersionAdapters;
import dev.pandadevx.core.runtime.packet.PacketEventsDisplayTransport;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.logging.Level;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.ServicesManager;
import org.bukkit.plugin.java.JavaPlugin;

/** Bukkit entry point for PandaCore. */
public final class PandaCorePlugin extends JavaPlugin {
    private PandaCoreRuntime runtime;

    @Override
    public void onEnable() {
        try {
            checkPacketEvents();
            saveDefaultConfig();
            RuntimeSettings settings = RuntimeConfigLoader.load(new File(getDataFolder(), "config.yml"));
            BukkitSchedulerService scheduler = new BukkitSchedulerService(this, settings.workerQueueCapacity());
            MinecraftVersionAdapters minecraft = MinecraftVersionAdapters.detect();
            PacketEventsDisplayTransport packets = new PacketEventsDisplayTransport(minecraft);
            Path glyphStorePath = getDataFolder().toPath().resolve("assets").resolve("glyph-allocations.json");
            BukkitPackDeliveryService packDelivery = new BukkitPackDeliveryService(settings.pack());
            DefaultAssetService assets = new DefaultAssetService(new JsonGlyphAllocationStore(glyphStorePath),
                    packDelivery);
            PackBuildService packs = new PackBuildService(new ResourcePackCompiler(minecraft.resourcePackLayout()),
                    getDataFolder().toPath().resolve("pack"));
            BukkitItemIdentityStore itemIdentity = new BukkitItemIdentityStore(this);
            DefaultItemService items = new DefaultItemService(itemIdentity, minecraft.itemModelBinder(),
                    assets::hasLoadedPack);
            BukkitVirtualDisplayService displays = new BukkitVirtualDisplayService(this, packets, minecraft,
                    assets::hasLoadedPack);
            runtime = new PandaCoreRuntime(settings, scheduler, new BukkitTextService(), itemIdentity,
                    displays, assets, items);
            ServicesManager services = getServer().getServicesManager();
            PandaCore provider = runtime;
            runtime.start(onClose -> {
                // Registration can notify listeners before it returns. Close scheduling before withdrawal.
                onClose.accept(() -> {
                    try {
                        scheduler.close();
                    } finally {
                        services.unregister(PandaCore.class, provider);
                    }
                });
                scheduler.start();
                packs.start(scheduler.openScope(this), onClose);
                packDelivery.start(this, onClose);
                packets.start(onClose);
                displays.start(onClose);
                assets.start(this, onClose);
                items.start(this, onClose);
                assets.onSealed(snapshot -> packs.rebuild(snapshot,
                        (manifest, failure) -> reportPackBuild(packDelivery, manifest, failure)));
                services.register(PandaCore.class, provider, this, ServicePriority.Normal);
            });
            getLogger().info("Runtime started with worker queue capacity " + runtime.settings().workerQueueCapacity()
                    + " (pack delivery " + (settings.pack().enabled() ? "enabled" : "disabled") + ")");
        } catch (RuntimeException failure) {
            getLogger().log(Level.SEVERE, "Runtime startup failed: " + failure.getMessage(), failure);
            getServer().getPluginManager().disablePlugin(this);
        } catch (Error failure) {
            getServer().getPluginManager().disablePlugin(this);
            throw failure;
        }
    }

    @Override
    public void onDisable() {
        if (runtime != null) {
            try {
                runtime.close();
                getLogger().info("Runtime stopped");
            } finally {
                runtime = null;
            }
        }
    }

    private void reportPackBuild(BukkitPackDeliveryService packDelivery, PackManifest manifest, Throwable failure) {
        if (failure != null) {
            getLogger().log(Level.SEVERE, "Resource pack compilation failed: " + failure.getMessage(), failure);
        } else {
            packDelivery.activateRevision(manifest.sha1(), manifest.sizeBytes(), manifest.packFormat(),
                    manifest.sha1Bytes());
            getLogger().info("Compiled resource pack " + manifest.sha1() + " (" + manifest.sizeBytes() + " bytes, "
                    + manifest.entries().size() + " entries)");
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
