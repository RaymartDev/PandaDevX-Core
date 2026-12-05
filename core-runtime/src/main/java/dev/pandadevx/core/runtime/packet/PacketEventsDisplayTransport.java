package dev.pandadevx.core.runtime.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.EventManager;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.manager.player.PlayerManager;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Internal transport for item and scale updates to a known ItemDisplay. */
public final class PacketEventsDisplayTransport implements AutoCloseable {
    @FunctionalInterface
    public interface Listener {
        /** Runs on the packet thread. Return the update to pass it, replace its fields, or return null to cancel. */
        DisplayUpdate onUpdate(DisplayUpdate update);
    }

    /** Submissions and matching outbound packets. An intercepted packet counts once across all owners. */
    public record Counters(long submitted, long observed, long modified, long cancelled) { }

    private enum State { NEW, RUNNING, CLOSED }

    private record Target(UUID viewerId, int displayEntityId) { }

    private record Registration(Scope owner, Listener listener) { }

    private final ConcurrentMap<UUID, ConcurrentMap<Integer, CopyOnWriteArrayList<Registration>>> listeners =
            new ConcurrentHashMap<>();
    private final AtomicLong submitted = new AtomicLong();
    private final AtomicLong observed = new AtomicLong();
    private final AtomicLong modified = new AtomicLong();
    private final AtomicLong cancelled = new AtomicLong();
    private final PacketListenerAbstract packetListener = new PacketListenerAbstract() {
        @Override
        public void onPacketSend(PacketSendEvent event) {
            intercept(event);
        }
    };
    private EventManager events;
    private PlayerManager players;
    private ServerVersion serverVersion;
    private volatile State state = State.NEW;

    public void start(Consumer<Runnable> onClose) {
        requireServerThread();
        if (state != State.NEW) {
            throw new IllegalStateException("Cannot start display packet transport in state " + state);
        }
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        events = api.getEventManager();
        players = api.getPlayerManager();
        serverVersion = api.getServerManager().getVersion();
        onClose.accept(this::close);
        events.registerListener(packetListener);
        state = State.RUNNING;
    }

    /** Capture the viewer UUID and ItemDisplay ID on the server thread before registering. */
    public Scope openScope() {
        requireSupportedServer();
        return new Scope();
    }

    /** Submit an update for the viewer's current play connection, through the normal listener chain. */
    public void send(Player viewer, int displayEntityId, DisplayUpdate update) {
        requireSupportedServer();
        if (!viewer.isOnline()) {
            throw new IllegalStateException("Display updates require an online viewer");
        }
        User user = players.getUser(viewer);
        if (user == null || user.getEncoderState() != ConnectionState.PLAY
                || user.getClientVersion() != ItemDisplayMetadata12111.CLIENT_VERSION) {
            throw new IllegalStateException("Display updates require a connected Minecraft 1.21.11 viewer");
        }
        user.sendPacket(new WrapperPlayServerEntityMetadata(displayEntityId, ItemDisplayMetadata12111.encode(update)));
        submitted.incrementAndGet();
    }

    public Counters counters() {
        return new Counters(submitted.get(), observed.get(), modified.get(), cancelled.get());
    }

    @Override
    public void close() {
        requireServerThread();
        if (state == State.CLOSED) {
            return;
        }
        state = State.CLOSED;
        listeners.clear();
        if (events != null) {
            events.unregisterListener(packetListener);
        }
    }

    private void intercept(PacketSendEvent event) {
        if (state != State.RUNNING || listeners.isEmpty() || event.isCancelled()
                || event.getPacketType() != PacketType.Play.Server.ENTITY_METADATA
                || event.getServerVersion() != ServerVersion.V_1_21_11
                || event.getUser().getClientVersion() != ItemDisplayMetadata12111.CLIENT_VERSION) {
            return;
        }
        UUID viewerId = event.getUser().getUUID();
        var viewerListeners = viewerId == null ? null : listeners.get(viewerId);
        if (viewerListeners == null) {
            return;
        }
        WrapperPlayServerEntityMetadata packet = new WrapperPlayServerEntityMetadata(event);
        var registrations = viewerListeners.get(packet.getEntityId());
        if (registrations == null) {
            return;
        }
        DisplayUpdate original = ItemDisplayMetadata12111.decode(packet.getEntityMetadata());
        if (original == null) {
            return;
        }
        DisplayUpdate current = original;
        boolean notified = false;
        for (Registration registration : registrations) {
            if (state != State.RUNNING || registration.owner().closed) {
                continue;
            }
            if (!notified) {
                observed.incrementAndGet();
                notified = true;
            }
            current = registration.listener().onUpdate(current);
            if (current == null) {
                event.setCancelled(true);
                cancelled.incrementAndGet();
                return;
            }
        }
        if (!original.equals(current)) {
            packet.setEntityMetadata(ItemDisplayMetadata12111.replace(packet.getEntityMetadata(), original, current));
            event.markForReEncode(true);
            modified.incrementAndGet();
        }
    }

    private void requireSupportedServer() {
        requireServerThread();
        if (state != State.RUNNING) {
            throw new IllegalStateException("Display packet transport is " + state);
        }
        if (serverVersion != ServerVersion.V_1_21_11) {
            throw new IllegalStateException("Display metadata requires Minecraft 1.21.11, found " + serverVersion);
        }
    }

    private static void requireServerThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Display packet lifecycle and submission require the Bukkit server thread");
        }
    }

    /** Owns registrations made on the server thread. A callback already in flight can finish after close. */
    public final class Scope implements AutoCloseable {
        private final Set<Target> targets = new HashSet<>();
        private volatile boolean closed;

        private Scope() { }

        /** Listeners see prior replacements in registration order. Cancellation ends dispatch for this packet. */
        public void listen(UUID viewerId, int displayEntityId, Listener listener) {
            requireSupportedServer();
            if (closed) {
                throw new IllegalStateException("Display packet listener scope is closed");
            }
            Target target = new Target(Objects.requireNonNull(viewerId), displayEntityId);
            Registration registration = new Registration(this, Objects.requireNonNull(listener));
            targets.add(target);
            listeners.computeIfAbsent(viewerId, ignored -> new ConcurrentHashMap<>())
                    .computeIfAbsent(displayEntityId, ignored -> new CopyOnWriteArrayList<>()).add(registration);
        }

        @Override
        public void close() {
            requireServerThread();
            if (closed) {
                return;
            }
            closed = true;
            for (Target target : targets) {
                listeners.computeIfPresent(target.viewerId(), (ignored, viewerListeners) -> {
                    viewerListeners.computeIfPresent(target.displayEntityId(), (entityId, registrations) -> {
                        registrations.removeIf(registration -> registration.owner() == this);
                        return registrations.isEmpty() ? null : registrations;
                    });
                    return viewerListeners.isEmpty() ? null : viewerListeners;
                });
            }
            targets.clear();
        }
    }
}
