package dev.pandadevx.core.platform;

import dev.pandadevx.core.api.AssetService.PackDeliveryStatus;
import dev.pandadevx.core.api.AssetService.PackInfo;
import dev.pandadevx.core.api.AssetService.PlayerPackState;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;
import org.bukkit.plugin.Plugin;

/**
 * Delivers compiled resource pack revisions via an external URL and tracks per-player status by UUID and revision.
 * Uses additive pack requests keyed by a deterministic revision UUID so unrelated server packs are left untouched.
 */
public final class BukkitPackDeliveryService implements PackDelivery, Listener, AutoCloseable {
    private static final int SHA1_BYTE_LENGTH = 20;

    private final PackDeliverySettings settings;
    private final PackSender sender;
    private final Runnable threadGuard;
    private final Map<UUID, TrackedDelivery> players = new HashMap<>();

    private Plugin hostPlugin;
    private ActiveRevision activeRevision;
    private boolean closed;

    public BukkitPackDeliveryService(PackDeliverySettings settings) {
        this(settings, new BukkitPackSender(), BukkitPackDeliveryService::requirePrimaryThread);
    }

    public BukkitPackDeliveryService(PackDeliverySettings settings, PackSender sender, Runnable threadGuard) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.sender = Objects.requireNonNull(sender, "sender");
        this.threadGuard = Objects.requireNonNull(threadGuard, "threadGuard");
    }

    /** Returns the deterministic pack UUID sent to clients for the given compiled pack revision SHA-1. */
    public static UUID packIdForRevision(String revision) {
        Objects.requireNonNull(revision, "revision");
        return UUID.nameUUIDFromBytes(("pandacore:pack:" + revision).getBytes(StandardCharsets.UTF_8));
    }

    public void start(Plugin plugin, Consumer<Runnable> onClose) {
        threadGuard.run();
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(onClose, "onClose");
        if (hostPlugin != null || closed) {
            throw new IllegalStateException("Pack delivery service already started");
        }
        hostPlugin = plugin;
        onClose.accept(this::close);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Publishes a newly compiled pack revision on the server thread.
     * When delivery is enabled, online players who do not yet hold this revision receive it automatically.
     */
    public void activateRevision(String revision, long sizeBytes, int packFormat, byte[] sha1Bytes) {
        threadGuard.run();
        Objects.requireNonNull(revision, "revision");
        Objects.requireNonNull(sha1Bytes, "sha1Bytes");
        if (sha1Bytes.length != SHA1_BYTE_LENGTH) {
            throw new IllegalArgumentException("Expected 20-byte SHA-1 digest, got " + sha1Bytes.length);
        }
        if (closed) {
            return;
        }
        PackInfo info = new PackInfo(revision, sizeBytes, packFormat, settings.enabled());
        UUID packId = packIdForRevision(revision);
        ActiveRevision next = new ActiveRevision(info, packId, sha1Bytes.clone());
        activeRevision = next;
        if (!settings.enabled() || hostPlugin == null) {
            return;
        }
        for (Player player : hostPlugin.getServer().getOnlinePlayers()) {
            TrackedDelivery current = players.get(player.getUniqueId());
            if (current == null || !current.revision().equals(revision)) {
                deliverInternal(player, next);
            }
        }
    }

    @Override
    public Optional<PackInfo> activePack() {
        threadGuard.run();
        if (closed || activeRevision == null) {
            return Optional.empty();
        }
        return Optional.of(activeRevision.info());
    }

    @Override
    public PlayerPackState packState(UUID playerId) {
        threadGuard.run();
        Objects.requireNonNull(playerId, "playerId");
        if (closed) {
            return new PlayerPackState(playerId, null, PackDeliveryStatus.UNAVAILABLE);
        }
        TrackedDelivery tracked = players.get(playerId);
        if (tracked == null) {
            return new PlayerPackState(playerId, null, PackDeliveryStatus.UNAVAILABLE);
        }
        return new PlayerPackState(playerId, tracked.revision(), tracked.status());
    }

    @Override
    public boolean hasLoadedPack(UUID playerId) {
        threadGuard.run();
        Objects.requireNonNull(playerId, "playerId");
        if (closed || !settings.enabled() || activeRevision == null) {
            return false;
        }
        TrackedDelivery tracked = players.get(playerId);
        return tracked != null
                && tracked.status().isLoaded()
                && tracked.revision().equals(activeRevision.info().revision());
    }

    @Override
    public boolean deliverPack(Player player) {
        threadGuard.run();
        Objects.requireNonNull(player, "player");
        if (closed || !settings.enabled() || activeRevision == null || !player.isOnline()) {
            return false;
        }
        deliverInternal(player, activeRevision);
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (closed) {
            return;
        }
        Player player = event.getPlayer();
        players.remove(player.getUniqueId());
        if (settings.enabled() && activeRevision != null) {
            deliverInternal(player, activeRevision);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onResourcePackStatus(PlayerResourcePackStatusEvent event) {
        if (closed) {
            return;
        }
        UUID playerId = event.getPlayer().getUniqueId();
        TrackedDelivery tracked = players.get(playerId);
        if (tracked == null || !tracked.packId().equals(event.getID())) {
            return;
        }
        PackDeliveryStatus mapped = mapStatus(event.getStatus());
        players.put(playerId, new TrackedDelivery(tracked.revision(), tracked.packId(), mapped));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        players.remove(event.getPlayer().getUniqueId());
    }

    @Override
    public void close() {
        threadGuard.run();
        if (closed) {
            return;
        }
        closed = true;
        if (hostPlugin != null) {
            HandlerList.unregisterAll(this);
            hostPlugin = null;
        }
        players.clear();
        activeRevision = null;
    }

    private void deliverInternal(Player player, ActiveRevision target) {
        UUID playerId = player.getUniqueId();
        TrackedDelivery previous = players.get(playerId);
        if (previous != null && !previous.packId().equals(target.packId())) {
            sender.removePack(player, previous.packId());
        }
        String resolvedUrl = settings.resolveUrl(target.info().revision());
        players.put(playerId, new TrackedDelivery(target.info().revision(), target.packId(), PackDeliveryStatus.PENDING));
        sender.addPack(player, target.packId(), resolvedUrl, target.sha1Bytes().clone(),
                settings.nullablePrompt(), settings.required());
    }

    private static PackDeliveryStatus mapStatus(Status status) {
        return switch (status) {
            case ACCEPTED -> PackDeliveryStatus.ACCEPTED;
            case DOWNLOADED -> PackDeliveryStatus.DOWNLOADED;
            case SUCCESSFULLY_LOADED -> PackDeliveryStatus.LOADED;
            case DECLINED -> PackDeliveryStatus.DECLINED;
            case FAILED_DOWNLOAD, INVALID_URL, FAILED_RELOAD, DISCARDED -> PackDeliveryStatus.FAILED;
        };
    }

    private static void requirePrimaryThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Pack delivery operations must run on the Bukkit server thread");
        }
    }

    private record ActiveRevision(PackInfo info, UUID packId, byte[] sha1Bytes) {}

    private record TrackedDelivery(String revision, UUID packId, PackDeliveryStatus status) {}
}
