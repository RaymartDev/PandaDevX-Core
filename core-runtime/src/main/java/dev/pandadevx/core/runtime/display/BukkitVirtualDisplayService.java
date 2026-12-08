package dev.pandadevx.core.runtime.display;

import dev.pandadevx.core.api.VirtualDisplayService;
import dev.pandadevx.core.runtime.minecraft.MinecraftVersionAdapters;
import dev.pandadevx.core.runtime.packet.DisplayTransform;
import dev.pandadevx.core.runtime.packet.DisplayUpdate;
import dev.pandadevx.core.runtime.packet.DisplayUpdate.Scale;
import dev.pandadevx.core.runtime.packet.PacketEventsDisplayTransport;
import dev.pandadevx.core.runtime.packet.PacketEventsDisplayTransport.Connection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.SequencedSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/** Reconciles explicit audiences with the server's current entity tracking. */
public final class BukkitVirtualDisplayService implements VirtualDisplayService, Listener, AutoCloseable {
    private static final int CHECKS_PER_TICK = 256;

    private final Plugin plugin;
    private final PacketEventsDisplayTransport packets;
    private final MinecraftVersionAdapters minecraft;
    private final Predicate<UUID> hasLoadedPack;
    private final Map<Plugin, Set<OwnedScope>> owners = new HashMap<>();
    private final Map<UUID, Audience> audiences = new HashMap<>();
    private final SequencedSet<Tracking> pending = new LinkedHashSet<>();
    private BukkitTask task;
    private boolean running;

    public BukkitVirtualDisplayService(Plugin plugin, PacketEventsDisplayTransport packets,
                                       MinecraftVersionAdapters minecraft) {
        this(plugin, packets, minecraft, viewerId -> false);
    }

    public BukkitVirtualDisplayService(Plugin plugin, PacketEventsDisplayTransport packets,
                                       MinecraftVersionAdapters minecraft, Predicate<UUID> hasLoadedPack) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.packets = Objects.requireNonNull(packets, "packets");
        this.minecraft = Objects.requireNonNull(minecraft, "minecraft");
        this.hasLoadedPack = Objects.requireNonNull(hasLoadedPack, "hasLoadedPack");
    }

    /** Resolves the effective display metadata for a viewer based on whether they loaded the active resource pack. */
    static DisplayUpdate resolveMetadata(Appearance appearance, boolean packLoaded) {
        Objects.requireNonNull(appearance, "appearance");
        float scale = appearance.scale();
        String itemKey = appearance.item().getKey().toString();
        NamespacedKey model = appearance.itemModel();
        boolean useModel = model != null && (NamespacedKey.MINECRAFT.equals(model.getNamespace()) || packLoaded);
        return new DisplayUpdate(itemKey, useModel ? model.toString() : null, new Scale(scale, scale, scale));
    }

    public void start(Consumer<Runnable> onClose) {
        requireServerThread();
        onClose.accept(this::close);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::reconcile, 1, 1);
        running = true;
    }

    @Override
    public Scope openScope(Plugin owner) {
        requireServerThread();
        if (!running || !owner.isEnabled()) {
            throw new IllegalStateException("Virtual display scopes require PandaCore and the owner to be enabled");
        }
        OwnedScope scope = new OwnedScope(owner);
        owners.computeIfAbsent(owner, ignored -> new HashSet<>()).add(scope);
        return scope;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        resetViewer(event.getPlayer(), false);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        resetViewer(event.getPlayer(), true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        resetViewer(event.getPlayer(), true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onOwnerDisable(PluginDisableEvent event) {
        closeScopes(event.getPlugin());
    }

    private void resetViewer(Player viewer, boolean sendDestroy) {
        Audience audience = audiences.get(viewer.getUniqueId());
        if (audience != null) {
            for (Tracking tracking : audience.displays) {
                tracking.despawn(sendDestroy ? viewer : null);
            }
        }
    }

    private void reconcile() {
        if (pending.isEmpty()) {
            return;
        }
        Map<Player, Set<Player>> trackedBy = new HashMap<>();
        Map<OwnedDisplay, AttachmentFrame> frames = new HashMap<>();
        int checks = Math.min(CHECKS_PER_TICK, pending.size());
        for (int i = 0; i < checks; i++) {
            Tracking tracking = pending.removeFirst();
            pending.addLast(tracking);
            try {
                tracking.reconcile(trackedBy, frames);
                tracking.failed = false;
            } catch (RuntimeException failure) {
                if (!tracking.failed) {
                    plugin.getLogger().log(Level.WARNING, "Could not reconcile virtual display for "
                            + tracking.audience.viewerId, failure);
                    tracking.failed = true;
                }
            }
        }
    }

    private void closeScopes(Plugin owner) {
        Set<OwnedScope> scopes = owners.remove(owner);
        if (scopes != null) {
            scopes.forEach(OwnedScope::close);
        }
    }

    @Override
    public void close() {
        requireServerThread();
        running = false;
        if (task != null) {
            task.cancel();
            task = null;
        }
        HandlerList.unregisterAll(this);
        for (Plugin owner : Set.copyOf(owners.keySet())) {
            closeScopes(owner);
        }
    }

    private static void requireServerThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Virtual display operations require the Bukkit server thread");
        }
    }

    private final class OwnedScope implements Scope {
        private final Plugin owner;
        private final Set<OwnedDisplay> displays = new HashSet<>();
        private boolean closed;

        private OwnedScope(Plugin owner) {
            this.owner = owner;
        }

        @Override
        public Display create(UUID subjectId, Appearance appearance) {
            return createDisplay(subjectId, appearance, null);
        }

        @Override
        public Display createAttachment(UUID subjectId, Appearance appearance, WearerVisibility wearerVisibility) {
            return createDisplay(subjectId, appearance, Objects.requireNonNull(wearerVisibility, "wearerVisibility"));
        }

        private Display createDisplay(UUID subjectId, Appearance appearance, WearerVisibility wearerVisibility) {
            requireServerThread();
            if (closed || !owner.isEnabled()) {
                throw new IllegalStateException("Virtual display scope is closed");
            }
            OwnedDisplay display = new OwnedDisplay(this, Objects.requireNonNull(subjectId), appearance,
                    wearerVisibility);
            displays.add(display);
            return display;
        }

        @Override
        public void close() {
            requireServerThread();
            if (closed) {
                return;
            }
            closed = true;
            for (OwnedDisplay display : Set.copyOf(displays)) {
                display.close();
            }
            owners.computeIfPresent(owner, (ignored, scopes) -> {
                scopes.remove(this);
                return scopes.isEmpty() ? null : scopes;
            });
        }
    }

    private final class OwnedDisplay implements Display {
        private final OwnedScope scope;
        private final UUID subjectId;
        private final WearerVisibility wearerVisibility;
        private final Map<UUID, Tracking> viewers = new HashMap<>();
        private Appearance appearance;
        private DisplayUpdate vanillaMetadata;
        private DisplayUpdate customMetadata;
        private boolean requiresPack;
        private boolean closed;

        private OwnedDisplay(OwnedScope scope, UUID subjectId, Appearance appearance,
                             WearerVisibility wearerVisibility) {
            this.scope = scope;
            this.subjectId = subjectId;
            this.wearerVisibility = wearerVisibility;
            update(appearance);
        }

        @Override
        public void update(Appearance appearance) {
            requireOpen();
            this.appearance = Objects.requireNonNull(appearance);
            vanillaMetadata = resolveMetadata(appearance, false);
            customMetadata = resolveMetadata(appearance, true);
            NamespacedKey model = appearance.itemModel();
            requiresPack = model != null && !NamespacedKey.MINECRAFT.equals(model.getNamespace());
        }

        private DisplayUpdate metadataFor(UUID viewerId) {
            if (!requiresPack || hasLoadedPack.test(viewerId)) {
                return customMetadata;
            }
            return vanillaMetadata;
        }

        @Override
        public void setVisible(UUID viewerId, boolean eligible) {
            requireOpen();
            Objects.requireNonNull(viewerId);
            if (eligible) {
                viewers.computeIfAbsent(viewerId, id -> {
                    Audience audience = audiences.computeIfAbsent(id, Audience::new);
                    Tracking tracking = new Tracking(this, audience);
                    audience.displays.add(tracking);
                    pending.add(tracking);
                    return tracking;
                });
            } else {
                Tracking tracking = viewers.remove(viewerId);
                if (tracking != null) {
                    tracking.close();
                }
            }
        }

        @Override
        public void close() {
            requireServerThread();
            if (closed) {
                return;
            }
            closed = true;
            viewers.values().forEach(Tracking::close);
            viewers.clear();
            scope.displays.remove(this);
        }

        private void requireOpen() {
            requireServerThread();
            if (closed) {
                throw new IllegalStateException("Virtual display is closed");
            }
        }

        private boolean isAttachment() {
            return wearerVisibility != null;
        }

        private AttachmentFrame frame(Player subject) {
            if (!isAttachment()) {
                return AttachmentFrame.reference(subject.getLocation(), appearance);
            }
            return AttachmentFrame.attachment(subject, appearance, minecraft.attachmentGeometry());
        }
    }

    private final class Tracking {
        private final OwnedDisplay display;
        private final Audience audience;
        private Spawn spawned;
        private boolean failed;

        private Tracking(OwnedDisplay display, Audience audience) {
            this.display = display;
            this.audience = audience;
        }

        private void reconcile(Map<Player, Set<Player>> trackedBy, Map<OwnedDisplay, AttachmentFrame> frames) {
            Player viewer = Bukkit.getPlayer(audience.viewerId);
            Player subject = Bukkit.getPlayer(display.subjectId);
            if (viewer == null || subject == null || viewer.isDead() || subject.isDead()
                    || viewer.getWorld() != subject.getWorld()
                    || (viewer != subject && (!viewer.canSee(subject)
                    || !trackedBy.computeIfAbsent(subject, Player::getTrackedBy).contains(viewer)))
                    || (viewer == subject && display.isAttachment()
                    && !WearerVisibilityPolicy.shouldShowToWearer(display.wearerVisibility, subject.getPose(),
                    subject.getLocation().getPitch(), display.appearance))) {
                despawn(viewer);
                return;
            }
            if (spawned != null && !spawned.connection.isCurrent(viewer)) {
                despawn(null);
            }
            if (spawned != null && spawned.subjectId != subject.getEntityId()) {
                despawn(viewer);
            }
            AttachmentFrame frame = frames.computeIfAbsent(display, ignored -> display.frame(subject));
            DisplayUpdate targetMetadata = display.metadataFor(audience.viewerId);
            boolean passenger = display.isAttachment();
            if (spawned == null) {
                Connection connection = packets.connection(viewer);
                if (connection != null) {
                    int id = packets.reserveEntityId(viewer.getWorld(), audience.spawnedIds::contains);
                    int subjectId = subject.getEntityId();
                    int[] initialPassengers = passenger ? subject.getPassengers().stream().filter(viewer::canSee)
                            .mapToInt(Entity::getEntityId).toArray() : null;
                    connection.spawn(id, frame.position(), targetMetadata, frame.transform());
                    if (passenger) {
                        try {
                            connection.mount(subjectId, id, initialPassengers);
                        } catch (RuntimeException failure) {
                            try {
                                connection.destroy(id);
                            } catch (RuntimeException cleanupFailure) {
                                failure.addSuppressed(cleanupFailure);
                            }
                            throw failure;
                        }
                    }
                    spawned = new Spawn(id, subjectId, connection, frame, targetMetadata);
                    audience.spawnedIds.add(id);
                }
                return;
            }
            DisplayUpdate changedItem = targetMetadata.equals(spawned.metadata) ? null : targetMetadata;
            DisplayTransform changedTransform = Objects.equals(frame.transform(), spawned.frame.transform())
                    ? null : frame.transform();
            if (changedItem != null || changedTransform != null) {
                spawned.connection.update(spawned.id, changedItem, changedTransform);
                spawned.metadata = targetMetadata;
            }
            if (!passenger && !frame.position().equals(spawned.frame.position())) {
                spawned.connection.move(spawned.id, frame.position());
            }
            spawned.frame = frame;
        }

        private void despawn(Player viewer) {
            Spawn previous = spawned;
            if (previous == null) {
                return;
            }
            spawned = null;
            audience.spawnedIds.remove(previous.id);
            boolean sendPackets = viewer != null && previous.connection.isCurrent(viewer);
            try {
                try {
                    if (display.isAttachment()) {
                        previous.connection.unmount(previous.subjectId, previous.id, sendPackets);
                    }
                } finally {
                    if (sendPackets) {
                        previous.connection.destroy(previous.id);
                    }
                }
            } catch (RuntimeException failure) {
                plugin.getLogger().log(Level.WARNING, "Could not destroy virtual display for "
                        + audience.viewerId, failure);
            }
        }

        private void close() {
            despawn(Bukkit.getPlayer(audience.viewerId));
            pending.remove(this);
            audience.displays.remove(this);
            if (audience.displays.isEmpty()) {
                audiences.remove(audience.viewerId);
            }
        }
    }

    private static final class Audience {
        private final UUID viewerId;
        private final Set<Tracking> displays = new HashSet<>();
        private final Set<Integer> spawnedIds = new HashSet<>();

        private Audience(UUID viewerId) {
            this.viewerId = viewerId;
        }
    }

    private static final class Spawn {
        private final int id;
        private final int subjectId;
        private final Connection connection;
        private AttachmentFrame frame;
        private DisplayUpdate metadata;

        private Spawn(int id, int subjectId, Connection connection, AttachmentFrame frame, DisplayUpdate metadata) {
            this.id = id;
            this.subjectId = subjectId;
            this.connection = connection;
            this.frame = frame;
            this.metadata = metadata;
        }
    }
}
