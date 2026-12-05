package dev.pandadevx.core.platform;

import dev.pandadevx.core.api.TaskScope;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BukkitSchedulerServiceTest {
    private ServerMock server;
    private Plugin core;
    private Plugin consumer;
    private BukkitSchedulerService scheduler;

    @BeforeEach
    void startScheduler() {
        server = MockBukkit.mock();
        core = MockBukkit.createMockPlugin("PandaCore");
        consumer = MockBukkit.createMockPlugin("Consumer");
        scheduler = new BukkitSchedulerService(core, 1);
        scheduler.start();
    }

    @AfterEach
    void stopScheduler() {
        try {
            if (scheduler != null) {
                scheduler.close();
            }
        } finally {
            MockBukkit.unmock();
        }
    }

    @Test
    void runsDelayedCallbackOnceOnTheRequestedTick() {
        AtomicInteger calls = new AtomicInteger();
        scheduler.openScope(consumer).runLater(3, calls::incrementAndGet);

        server.getScheduler().performTicks(2);
        assertEquals(0, calls.get());
        server.getScheduler().performOneTick();
        assertEquals(1, calls.get());
        server.getScheduler().performOneTick();
        assertEquals(1, calls.get());
    }

    @Test
    void closingOneScopeKeepsAnotherScopeOfTheSamePluginActive() {
        TaskScope closed = scheduler.openScope(consumer);
        TaskScope active = scheduler.openScope(consumer);
        Probe removed = new Probe(closed);
        Probe kept = new Probe(active);
        fireServerLoad();

        closed.close();
        closed.close();
        fireServerLoad();
        server.getScheduler().performTicks(3);

        assertEquals(1, removed.events);
        assertEquals(0, removed.callbacks);
        assertEquals(2, kept.events);
        assertEquals(1, kept.callbacks);
    }

    @Test
    void disablingAndReenablingConsumerLeavesItsOldScopeClosed() {
        TaskScope old = scheduler.openScope(consumer);
        Probe removed = new Probe(old);
        Probe kept = new Probe(scheduler.openScope(core));
        fireServerLoad();

        server.getPluginManager().disablePlugin(consumer);
        server.getScheduler().performOneTick();
        server.getPluginManager().enablePlugin(consumer);
        Probe replacement = new Probe(scheduler.openScope(consumer));
        fireServerLoad();
        server.getScheduler().performTicks(3);

        assertEquals(1, removed.events);
        assertEquals(0, removed.callbacks);
        assertEquals(2, kept.events);
        assertEquals(1, kept.callbacks);
        assertEquals(1, replacement.events);
        assertEquals(1, replacement.callbacks);
        assertThrows(RejectedExecutionException.class, () -> old.runLater(0, () -> { }));
    }

    @Test
    void closingSchedulerClosesEveryScopeAndRejectsNewWork() {
        TaskScope scope = scheduler.openScope(consumer);
        Probe consumerProbe = new Probe(scope);
        Probe coreProbe = new Probe(scheduler.openScope(core));
        fireServerLoad();

        scheduler.close();
        fireServerLoad();
        server.getScheduler().performTicks(3);

        assertEquals(1, consumerProbe.events);
        assertEquals(0, consumerProbe.callbacks);
        assertEquals(1, coreProbe.events);
        assertEquals(0, coreProbe.callbacks);
        assertThrows(RejectedExecutionException.class, () -> scheduler.openScope(consumer));
        assertThrows(RejectedExecutionException.class, () -> scope.submit(() -> 1, (value, failure) -> { }));
    }

    @Test
    void closingQueuedScopeFreesCapacityWhileWorkerIsStillBusy() throws InterruptedException {
        TaskScope active = scheduler.openScope(consumer);
        TaskScope queued = scheduler.openScope(consumer);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try {
            active.submit(() -> {
                started.countDown();
                release.await();
                return 1;
            }, (value, failure) -> { });
            assertTrue(started.await(5, TimeUnit.SECONDS), "Worker should start before filling the queue");

            queued.submit(() -> 2, (value, failure) -> { });
            RejectedExecutionException rejection = assertThrows(RejectedExecutionException.class,
                    () -> active.submit(() -> 3, (value, failure) -> { }));
            assertTrue(rejection.getMessage().contains("capacity 1"));

            queued.close();
            assertDoesNotThrow(() -> active.submit(() -> 4, (value, failure) -> { }));
        } finally {
            active.close();
            release.countDown();
        }
    }

    private void fireServerLoad() {
        server.getPluginManager().callEvent(new ServerLoadEvent(ServerLoadEvent.LoadType.STARTUP));
    }

    static final class Probe implements Listener {
        private int events;
        private int callbacks;

        private Probe(TaskScope scope) {
            scope.registerListener(this);
            scope.runLater(3, () -> callbacks++);
        }

        @EventHandler
        public void onServerLoad(ServerLoadEvent event) {
            events++;
        }
    }
}
