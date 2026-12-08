package dev.pandadevx.core.platform;

import dev.pandadevx.core.api.AssetService.PackDeliveryStatus;
import dev.pandadevx.core.api.AssetService.PackInfo;
import dev.pandadevx.core.api.AssetService.PlayerPackState;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BukkitPackDeliveryServiceTest {
    private static final String REV_1 = "0123456789abcdef0123456789abcdef01234567";
    private static final String REV_2 = "fedcba9876543210fedcba9876543210fedcba98";
    private static final byte[] SHA1_1 = HexFormat.of().parseHex(REV_1);
    private static final byte[] SHA1_2 = HexFormat.of().parseHex(REV_2);
    private static final PackDeliverySettings ENABLED_SETTINGS = new PackDeliverySettings(
            true, "http://127.0.0.1:8080/pandacore-{sha1}.zip", "Apply PandaCore pack", false);

    private ServerMock server;
    private Plugin core;
    private RecordingPackSender sender;
    private BukkitPackDeliveryService service;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        core = MockBukkit.createMockPlugin("PandaCore");
        sender = new RecordingPackSender();
        service = new BukkitPackDeliveryService(ENABLED_SETTINGS, sender, () -> { });
        service.start(core, cleanup -> { });
    }

    @AfterEach
    void tearDown() {
        try {
            if (service != null) {
                service.close();
            }
        } finally {
            MockBukkit.unmock();
        }
    }

    @Test
    void deliversActiveRevisionOnJoinAndTracksFullLoadLifecycle() {
        service.activateRevision(REV_1, 1024L, 75, SHA1_1);
        PackInfo info = service.activePack().orElseThrow();
        assertEquals(REV_1, info.revision());
        assertEquals(1024L, info.sizeBytes());
        assertEquals(75, info.packFormat());
        assertTrue(info.deliveryEnabled());

        PlayerMock player = server.addPlayer("Alice");
        UUID playerId = player.getUniqueId();
        UUID expectedPackId = BukkitPackDeliveryService.packIdForRevision(REV_1);

        assertEquals(1, sender.added.size());
        SentPack sent = sender.added.getFirst();
        assertEquals(playerId, sent.playerId());
        assertEquals(expectedPackId, sent.packId());
        assertEquals("http://127.0.0.1:8080/pandacore-" + REV_1 + ".zip", sent.url());
        assertArrayEquals(SHA1_1, sent.sha1());
        assertEquals("Apply PandaCore pack", sent.prompt());
        assertFalse(sent.required());

        assertEquals(new PlayerPackState(playerId, REV_1, PackDeliveryStatus.PENDING), service.packState(playerId));
        assertFalse(service.hasLoadedPack(playerId));

        firePackStatus(player, expectedPackId, Status.ACCEPTED);
        assertEquals(PackDeliveryStatus.ACCEPTED, service.packState(playerId).status());
        assertFalse(service.hasLoadedPack(playerId));

        firePackStatus(player, expectedPackId, Status.DOWNLOADED);
        assertEquals(PackDeliveryStatus.DOWNLOADED, service.packState(playerId).status());
        assertFalse(service.hasLoadedPack(playerId));

        firePackStatus(player, expectedPackId, Status.SUCCESSFULLY_LOADED);
        PlayerPackState loaded = service.packState(playerId);
        assertEquals(PackDeliveryStatus.LOADED, loaded.status());
        assertTrue(loaded.isLoaded());
        assertTrue(loaded.isLoaded(REV_1));
        assertTrue(service.hasLoadedPack(playerId));
    }

    @Test
    void tracksDeclinedAndFailureStatusesForVanillaFallback() {
        service.activateRevision(REV_1, 512L, 75, SHA1_1);
        UUID packId = BukkitPackDeliveryService.packIdForRevision(REV_1);

        PlayerMock decliner = server.addPlayer("Bob");
        firePackStatus(decliner, packId, Status.DECLINED);
        assertEquals(PackDeliveryStatus.DECLINED, service.packState(decliner.getUniqueId()).status());
        assertFalse(service.hasLoadedPack(decliner.getUniqueId()));

        PlayerMock failed = server.addPlayer("Carol");
        firePackStatus(failed, packId, Status.FAILED_DOWNLOAD);
        assertEquals(PackDeliveryStatus.FAILED, service.packState(failed.getUniqueId()).status());
        assertFalse(service.hasLoadedPack(failed.getUniqueId()));

        firePackStatus(failed, packId, Status.INVALID_URL);
        assertEquals(PackDeliveryStatus.FAILED, service.packState(failed.getUniqueId()).status());

        firePackStatus(failed, packId, Status.FAILED_RELOAD);
        assertEquals(PackDeliveryStatus.FAILED, service.packState(failed.getUniqueId()).status());

        firePackStatus(failed, packId, Status.DISCARDED);
        assertEquals(PackDeliveryStatus.FAILED, service.packState(failed.getUniqueId()).status());
    }

    @Test
    void ignoresUnrelatedServerPackStatusEvents() {
        service.activateRevision(REV_1, 512L, 75, SHA1_1);
        UUID pandaPackId = BukkitPackDeliveryService.packIdForRevision(REV_1);
        UUID unrelatedPackId = UUID.randomUUID();

        PlayerMock player = server.addPlayer("Dana");
        firePackStatus(player, pandaPackId, Status.SUCCESSFULLY_LOADED);
        assertTrue(service.hasLoadedPack(player.getUniqueId()));

        firePackStatus(player, unrelatedPackId, Status.DECLINED);
        assertEquals(PackDeliveryStatus.LOADED, service.packState(player.getUniqueId()).status());
        assertTrue(service.hasLoadedPack(player.getUniqueId()));
    }

    @Test
    void revisionUpdateRemovesOldPackAndIgnoresStaleRevisionEvents() {
        service.activateRevision(REV_1, 512L, 75, SHA1_1);
        PlayerMock player = server.addPlayer("Eve");
        UUID packId1 = BukkitPackDeliveryService.packIdForRevision(REV_1);
        UUID packId2 = BukkitPackDeliveryService.packIdForRevision(REV_2);

        firePackStatus(player, packId1, Status.SUCCESSFULLY_LOADED);
        assertTrue(service.hasLoadedPack(player.getUniqueId()));

        service.activateRevision(REV_2, 768L, 75, SHA1_2);
        assertEquals(1, sender.removed.size());
        assertEquals(packId1, sender.removed.getFirst().packId());
        assertEquals(2, sender.added.size());
        assertEquals(packId2, sender.added.get(1).packId());
        assertEquals(new PlayerPackState(player.getUniqueId(), REV_2, PackDeliveryStatus.PENDING),
                service.packState(player.getUniqueId()));
        assertFalse(service.hasLoadedPack(player.getUniqueId()));

        // Late status for revision 1 must not mark revision 2 loaded.
        firePackStatus(player, packId1, Status.SUCCESSFULLY_LOADED);
        assertEquals(PackDeliveryStatus.PENDING, service.packState(player.getUniqueId()).status());
        assertFalse(service.hasLoadedPack(player.getUniqueId()));

        firePackStatus(player, packId2, Status.SUCCESSFULLY_LOADED);
        assertTrue(service.hasLoadedPack(player.getUniqueId()));
    }

    @Test
    void clearsStateOnDisconnectAndRedeliversOnReconnectOrExplicitTrigger() {
        service.activateRevision(REV_1, 512L, 75, SHA1_1);
        UUID packId = BukkitPackDeliveryService.packIdForRevision(REV_1);
        PlayerMock player = server.addPlayer("Frank");
        UUID playerId = player.getUniqueId();

        firePackStatus(player, packId, Status.SUCCESSFULLY_LOADED);
        assertTrue(service.hasLoadedPack(playerId));

        player.disconnect();
        PlayerPackState afterQuit = service.packState(playerId);
        assertEquals(PackDeliveryStatus.UNAVAILABLE, afterQuit.status());
        assertNull(afterQuit.revision());
        assertFalse(service.hasLoadedPack(playerId));
        assertFalse(service.deliverPack(player));

        player.reconnect();
        assertEquals(2, sender.added.size());
        assertEquals(PackDeliveryStatus.PENDING, service.packState(playerId).status());
        assertFalse(service.hasLoadedPack(playerId));

        firePackStatus(player, packId, Status.DECLINED);
        assertTrue(service.deliverPack(player));
        assertEquals(3, sender.added.size());
        assertEquals(PackDeliveryStatus.PENDING, service.packState(playerId).status());
    }

    @Test
    void disabledDeliveryReportsUnavailableAndSendsNothing() {
        service.close();
        service = new BukkitPackDeliveryService(PackDeliverySettings.DISABLED, sender, () -> { });
        service.start(core, cleanup -> { });
        service.activateRevision(REV_1, 512L, 75, SHA1_1);

        PackInfo info = service.activePack().orElseThrow();
        assertFalse(info.deliveryEnabled());

        PlayerMock player = server.addPlayer("Grace");
        assertTrue(sender.added.isEmpty());
        assertFalse(service.deliverPack(player));
        assertEquals(PackDeliveryStatus.UNAVAILABLE, service.packState(player.getUniqueId()).status());
        assertFalse(service.hasLoadedPack(player.getUniqueId()));
    }

    @Test
    void closeUnregistersListenerAndClearsTrackedPlayers() {
        service.activateRevision(REV_1, 512L, 75, SHA1_1);
        PlayerMock player = server.addPlayer("Heidi");
        UUID packId = BukkitPackDeliveryService.packIdForRevision(REV_1);
        firePackStatus(player, packId, Status.SUCCESSFULLY_LOADED);

        service.close();
        assertTrue(service.activePack().isEmpty());
        assertEquals(PackDeliveryStatus.UNAVAILABLE, service.packState(player.getUniqueId()).status());
        assertFalse(service.hasLoadedPack(player.getUniqueId()));
        assertFalse(service.deliverPack(player));

        // New players joining after close do not trigger delivery.
        server.addPlayer("Ivan");
        assertEquals(1, sender.added.size());
    }

    @Test
    void bukkitPackSenderDelegatesToAdditiveResourcePackMethods() {
        AtomicBoolean addCalled = new AtomicBoolean();
        AtomicBoolean removeCalled = new AtomicBoolean();
        UUID expectedPackId = BukkitPackDeliveryService.packIdForRevision(REV_1);
        Player proxy = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[] {Player.class},
                (instance, method, args) -> {
                    if ("addResourcePack".equals(method.getName())) {
                        assertEquals(expectedPackId, args[0]);
                        assertEquals("https://cdn.example.com/pack.zip", args[1]);
                        assertArrayEquals(SHA1_1, (byte[]) args[2]);
                        assertEquals("Prompt", args[3]);
                        assertEquals(Boolean.TRUE, args[4]);
                        addCalled.set(true);
                        return null;
                    }
                    if ("removeResourcePack".equals(method.getName())) {
                        assertEquals(expectedPackId, args[0]);
                        removeCalled.set(true);
                        return null;
                    }
                    throw new AssertionError("Unexpected method call: " + method.getName());
                });

        BukkitPackSender bukkitSender = new BukkitPackSender();
        bukkitSender.addPack(proxy, expectedPackId, "https://cdn.example.com/pack.zip", SHA1_1, "Prompt", true);
        bukkitSender.removePack(proxy, expectedPackId);
        assertTrue(addCalled.get());
        assertTrue(removeCalled.get());
    }

    private void firePackStatus(PlayerMock player, UUID packId, Status status) {
        server.getPluginManager().callEvent(new PlayerResourcePackStatusEvent(player, packId, status));
    }

    private record SentPack(UUID playerId, UUID packId, String url, byte[] sha1, String prompt, boolean required) {
        SentPack {
            sha1 = Arrays.copyOf(sha1, sha1.length);
        }
    }

    private record RemovedPack(UUID playerId, UUID packId) {}

    private static final class RecordingPackSender implements PackSender {
        private final List<SentPack> added = new ArrayList<>();
        private final List<RemovedPack> removed = new ArrayList<>();

        @Override
        public void addPack(Player player, UUID packId, String url, byte[] sha1, String prompt, boolean required) {
            added.add(new SentPack(player.getUniqueId(), packId, url, sha1, prompt, required));
        }

        @Override
        public void removePack(Player player, UUID packId) {
            removed.add(new RemovedPack(player.getUniqueId(), packId));
        }
    }
}
