package dev.pandadevx.core.runtime.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.EventManager;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.manager.player.PlayerManager;
import com.github.retrooper.packetevents.netty.channel.ChannelHelper;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPassengers;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import dev.pandadevx.core.runtime.minecraft.MinecraftVersionAdapters;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.function.IntSupplier;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

/** Internal transport for ItemDisplay packets. */
public final class PacketEventsDisplayTransport implements AutoCloseable {
    @FunctionalInterface
    public interface Listener {
        /** Runs on the packet thread. Return the update to pass it, replace its fields, or return null to cancel. */
        DisplayUpdate onUpdate(DisplayUpdate update);
    }

    /** Submissions and matching outbound packets. An intercepted packet counts once across all owners. */
    public record Counters(long submitted, long observed, long modified, long cancelled) { }

    public record Position(double x, double y, double z, float yaw) {
        private Vector3d vector() {
            return new Vector3d(x, y, z);
        }
    }

    private enum State { NEW, RUNNING, CLOSED }

    private record Target(UUID viewerId, int displayEntityId) { }

    private record Registration(Scope owner, Listener listener) { }

    private MinecraftVersionAdapters minecraft;
    private final ConcurrentMap<UUID, ConcurrentMap<Integer, CopyOnWriteArrayList<Registration>>> listeners =
            new ConcurrentHashMap<>();
    // Each value is accessed exclusively on its user's channel event loop.
    private final ConcurrentMap<User, Map<Integer, Passengers>> mounted = new ConcurrentHashMap<>();
    private final AtomicLong submitted = new AtomicLong();
    private final AtomicLong observed = new AtomicLong();
    private final AtomicLong modified = new AtomicLong();
    private final AtomicLong cancelled = new AtomicLong();
    private final PacketListenerAbstract packetListener = new PacketListenerAbstract(PacketListenerPriority.HIGHEST) {
        @Override
        public void onPacketSend(PacketSendEvent event) {
            var type = event.getPacketType();
            if ((type != PacketType.Play.Server.SET_PASSENGERS && type != PacketType.Play.Server.ENTITY_METADATA)
                    || state != State.RUNNING || event.isCancelled()
                    || !minecraft.acceptsPacket(event.getServerVersion(), event.getUser().getClientVersion())) {
                return;
            }
            if (type == PacketType.Play.Server.SET_PASSENGERS) {
                mergePassengers(event);
            } else {
                interceptMetadata(event);
            }
        }
    };
    private EventManager events;
    private PlayerManager players;
    private volatile State state = State.NEW;

    public PacketEventsDisplayTransport() { }

    public PacketEventsDisplayTransport(MinecraftVersionAdapters minecraft) {
        this.minecraft = Objects.requireNonNull(minecraft, "minecraft");
    }

    public void start(Consumer<Runnable> onClose) {
        requireServerThread();
        if (state != State.NEW) {
            throw new IllegalStateException("Cannot start display packet transport in state " + state);
        }
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        if (minecraft == null) {
            // A plugin can construct the transport before PacketEvents enables.
            minecraft = MinecraftVersionAdapters.detect();
        }
        events = api.getEventManager();
        players = api.getPlayerManager();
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
        Connection connection = connection(viewer);
        if (connection == null) {
            throw new IllegalStateException("Display updates require a connected Minecraft "
                    + minecraft.displayMetadata().clientVersion().getReleaseName() + " viewer");
        }
        connection.update(displayEntityId, update);
    }

    public Connection connection(Player viewer) {
        requireSupportedServer();
        User user = currentUser(viewer);
        if (user == null || user.getEncoderState() != ConnectionState.PLAY
                || !minecraft.acceptsClient(user.getClientVersion())) {
            return null;
        }
        return new Connection(user);
    }

    public int reserveEntityId(World world, IntPredicate viewerHasId) {
        requireSupportedServer();
        return reserveEntityId(() -> SpigotReflectionUtil.generateEntityId(world),
                id -> viewerHasId.test(id) || SpigotReflectionUtil.getEntityById(world, id) != null);
    }

    static int reserveEntityId(IntSupplier nextId, IntPredicate occupied) {
        for (int attempt = 0; attempt < 16; attempt++) {
            int id = nextId.getAsInt();
            if (!occupied.test(id)) {
                return id;
            }
        }
        throw new IllegalStateException("Could not reserve an unoccupied display entity ID");
    }

    private User currentUser(Player viewer) {
        return viewer.isOnline() ? players.getUser(viewer) : null;
    }

    /** Submissions go to the captured connection even if the player's UUID is reused. */
    public final class Connection {
        private final User user;

        private Connection(User user) {
            this.user = user;
        }

        public boolean isCurrent(Player viewer) {
            return currentUser(viewer) == user && user.getEncoderState() == ConnectionState.PLAY;
        }

        public void spawn(int id, Position position, DisplayUpdate update, DisplayTransform transform) {
            var metadata = minecraft.displayMetadata().encode(update, transform, false);
            try {
                user.sendPacket(new WrapperPlayServerSpawnEntity(id, Optional.of(UUID.randomUUID()),
                        EntityTypes.ITEM_DISPLAY, position.vector(), 0, position.yaw(), position.yaw(), 0,
                        Optional.empty()));
                sendMetadata(new WrapperPlayServerEntityMetadata(id, metadata));
            } catch (RuntimeException failure) {
                try {
                    destroy(id);
                } catch (RuntimeException cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
                throw failure;
            }
        }

        public void update(int id, DisplayUpdate update) {
            update(id, update, null);
        }

        public void update(int id, DisplayUpdate update, DisplayTransform transform) {
            sendMetadata(new WrapperPlayServerEntityMetadata(id,
                    minecraft.displayMetadata().encode(update, transform, transform != null)));
        }

        private void sendMetadata(WrapperPlayServerEntityMetadata packet) {
            user.sendPacket(packet);
            submitted.incrementAndGet();
        }

        public void move(int id, Position position) {
            user.sendPacket(new WrapperPlayServerEntityTeleport(id, position.vector(), position.yaw(), 0, false));
        }

        public void destroy(int id) {
            user.sendPacket(new WrapperPlayServerDestroyEntities(id));
        }

        public void mount(int carrierId, int displayId, int[] initialPassengers) {
            ChannelHelper.runInEventLoop(user.getChannel(), () -> {
                if (state != State.RUNNING) {
                    return;
                }
                Passengers passengers = mounted.computeIfAbsent(user, ignored -> new HashMap<>())
                        .computeIfAbsent(carrierId, ignored -> new Passengers(initialPassengers));
                passengers.displays.add(displayId);
                sendPassengers(carrierId, passengers);
            });
        }

        public void unmount(int carrierId, int displayId, boolean sendPackets) {
            ChannelHelper.runInEventLoop(user.getChannel(), () -> {
                Map<Integer, Passengers> carriers = mounted.get(user);
                Passengers passengers = carriers == null ? null : carriers.get(carrierId);
                if (passengers != null && passengers.displays.remove(displayId)) {
                    try {
                        if (sendPackets) {
                            sendPassengers(carrierId, passengers);
                        }
                    } finally {
                        if (passengers.displays.isEmpty()) {
                            carriers.remove(carrierId);
                            if (carriers.isEmpty()) {
                                mounted.remove(user, carriers);
                            }
                        }
                    }
                }
            });
        }

        private void sendPassengers(int carrierId, Passengers passengers) {
            user.sendPacketSilently(new WrapperPlayServerSetPassengers(carrierId, passengers.withDisplays()));
        }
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

    private void mergePassengers(PacketSendEvent event) {
        Map<Integer, Passengers> carriers = mounted.get(event.getUser());
        if (carriers == null) {
            return;
        }
        WrapperPlayServerSetPassengers packet = new WrapperPlayServerSetPassengers(event);
        Passengers passengers = carriers.get(packet.getEntityId());
        if (passengers != null) {
            // Preserve the per-viewer packet list, including changes made by earlier listeners.
            passengers.setReal(packet.getPassengers());
            packet.setPassengers(passengers.withDisplays());
            event.markForReEncode(true);
        }
    }

    private void interceptMetadata(PacketSendEvent event) {
        if (listeners.isEmpty()) {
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
        DisplayMetadataCodec metadataCodec = minecraft.displayMetadata();
        DisplayUpdate original = metadataCodec.decode(packet.getEntityMetadata());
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
            packet.setEntityMetadata(metadataCodec.replace(packet.getEntityMetadata(), original, current));
            event.markForReEncode(true);
            modified.incrementAndGet();
        }
    }

    static final class Passengers {
        private int[] real;
        final Set<Integer> displays = new LinkedHashSet<>();

        Passengers(int[] real) {
            this.real = real.clone();
        }

        void setReal(int[] ids) {
            real = Arrays.stream(ids).filter(id -> !displays.contains(id)).toArray();
        }

        int[] withDisplays() {
            int[] result = Arrays.copyOf(real, real.length + displays.size());
            int index = real.length;
            for (int id : displays) {
                result[index++] = id;
            }
            return result;
        }
    }

    private void requireSupportedServer() {
        requireServerThread();
        if (state != State.RUNNING) {
            throw new IllegalStateException("Display packet transport is " + state);
        }
        minecraft.displayMetadata();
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
