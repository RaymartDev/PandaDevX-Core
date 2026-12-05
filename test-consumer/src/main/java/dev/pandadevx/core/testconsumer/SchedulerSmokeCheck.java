package dev.pandadevx.core.testconsumer;

import dev.pandadevx.core.api.PandaCore;
import dev.pandadevx.core.api.SchedulerService;
import dev.pandadevx.core.api.TaskScope;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bukkit.Server;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

/** Console-driven acceptance checks for a disposable server with queue capacity 1. */
final class SchedulerSmokeCheck {
    private final Plugin consumer;
    private final Server server;
    private final SchedulerService scheduler;
    private final CountDownLatch started = new CountDownLatch(1);
    private final Semaphore release = new Semaphore(0);
    private final AtomicBoolean workerFinished = new AtomicBoolean();
    private final AtomicBoolean workerInterrupted = new AtomicBoolean();
    private final AtomicBoolean ranOffThread = new AtomicBoolean();
    private final AtomicBoolean cancelledWorkerRan = new AtomicBoolean();
    private final Probe cancelled = new Probe();
    private final Probe surviving = new Probe();
    private int survivorCompletions;

    SchedulerSmokeCheck(Plugin consumer, SchedulerService scheduler) {
        this.consumer = consumer;
        this.server = consumer.getServer();
        this.scheduler = scheduler;
    }

    static boolean supports(String mode) {
        return switch (mode) {
            case "owners", "consumer-disable", "core-disable" -> true;
            default -> false;
        };
    }

    void start(String mode) {
        Plugin core = Objects.requireNonNull(server.getPluginManager().getPlugin("PandaCore"));
        Plugin observer = Objects.requireNonNull(server.getPluginManager().getPlugin("packetevents"));
        TaskScope scope = scheduler.openScope(consumer);
        scope.registerListener(cancelled);
        scope.submit(() -> {
            ranOffThread.set(!server.isPrimaryThread());
            started.countDown();
            release.acquireUninterruptibly();
            workerInterrupted.set(Thread.currentThread().isInterrupted());
            workerFinished.set(true);
            return 7;
        }, (result, failure) -> cancelled.callbacks++);
        new BukkitRunnable() {
            private int waitingTicks;

            @Override
            public void run() {
                if (started.getCount() == 0) {
                    cancel();
                    exercise(mode, core, observer, scope);
                } else if (++waitingTicks == 200) {
                    cancel();
                    release.release();
                    scope.close();
                    throw new AssertionError("Scheduler smoke check worker did not start");
                }
            }
        }.runTaskTimer(consumer, 1, 1);
    }

    private void exercise(String mode, Plugin core, Plugin observer, TaskScope scope) {
        TaskScope other = scheduler.openScope(core);
        try {
            other.registerListener(surviving);
            other.runLater(1, () -> {
                check(server.isPrimaryThread(), "Delayed callback must run on the server thread");
                surviving.callbacks++;
            });
            server.getPluginManager().callEvent(new ProbeEvent());
            check(cancelled.events == 1 && surviving.events == 1, "Both listeners should receive the first event");
            scope.runLater(5, () -> cancelled.callbacks++);
            scope.submit(() -> {
                cancelledWorkerRan.set(true);
                return 0;
            }, (result, failure) -> cancelled.callbacks++);
            expectRejection(() -> scope.submit(() -> 0, (value, failure) -> { }), "capacity 1");
            switch (mode) {
                case "owners" -> {
                    scope.close();
                    scope.close();
                }
                case "consumer-disable" -> server.getPluginManager().disablePlugin(consumer);
                case "core-disable" -> server.getPluginManager().disablePlugin(core);
                default -> throw new AssertionError(mode);
            }
            expectRejection(() -> scope.runLater(0, () -> cancelled.callbacks++), "closed");
            if (mode.equals("core-disable")) {
                expectRejection(() -> scheduler.openScope(consumer), "shutting down");
                expectRejection(() -> other.runLater(0, () -> surviving.callbacks++), "closed");
                check(server.getServicesManager().load(PandaCore.class) == null, "Service should be withdrawn");
            } else {
                if (mode.equals("consumer-disable")) {
                    expectRejection(() -> scheduler.openScope(consumer), "disabled or disabling");
                }
                exerciseSurvivingWorker(other);
            }
            server.getPluginManager().callEvent(new ProbeEvent());
        } finally {
            release.release();
        }
        server.getScheduler().runTaskLater(observer, () -> {
            try {
                check(ranOffThread.get(), "Worker must run off the server thread");
                check(workerFinished.get() && workerInterrupted.get(), "In-flight worker must receive interruption");
                check(!cancelledWorkerRan.get(), "Cancelled queued worker must be removed from the queue");
                check(cancelled.callbacks == 0 && cancelled.events == 1, "Closed scope delivered late work");
                if (mode.equals("core-disable")) {
                    check(surviving.callbacks == 0 && surviving.events == 1, "PandaCore shutdown left a scope active");
                } else {
                    check(surviving.callbacks == 1 && surviving.events == 2 && survivorCompletions == 2,
                            "Surviving scope should deliver its listener, timer, worker result and worker failure");
                }
                consumer.getLogger().info("Scheduler smoke check passed: " + mode);
            } finally {
                other.close();
            }
        }, 20);
    }

    private void exerciseSurvivingWorker(TaskScope scope) {
        scope.submit(() -> 42, (result, failure) -> {
            check(server.isPrimaryThread(), "Worker result must arrive on the server thread");
            check(failure == null && result == 42, "Surviving worker should return its result");
            survivorCompletions++;
            IllegalStateException expected = new IllegalStateException("intentional worker failure");
            scope.submit(() -> {
                throw expected;
            }, (unused, error) -> {
                check(server.isPrimaryThread(), "Worker failure must arrive on the server thread");
                check(unused == null && error == expected, "Completion should receive the original failure");
                survivorCompletions++;
            });
        });
    }

    private static void expectRejection(Runnable operation, String message) {
        try {
            operation.run();
            throw new AssertionError("Expected rejection containing " + message);
        } catch (RejectedExecutionException rejected) {
            check(rejected.getMessage().contains(message), "Unexpected rejection " + rejected.getMessage());
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static final class Probe implements Listener {
        private int events;
        private int callbacks;

        @EventHandler
        public void onProbe(ProbeEvent event) {
            events++;
        }
    }

    public static final class ProbeEvent extends Event {
        private static final HandlerList HANDLERS = new HandlerList();

        @Override
        public HandlerList getHandlers() {
            return HANDLERS;
        }

        public static HandlerList getHandlerList() {
            return HANDLERS;
        }
    }
}
