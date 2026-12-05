package dev.pandadevx.core.platform;

import dev.pandadevx.core.api.SchedulerService;
import dev.pandadevx.core.api.TaskScope;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import org.bukkit.Server;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/** Scheduler and Bukkit registrations for one PandaCore enable cycle. */
public final class BukkitSchedulerService implements SchedulerService, AutoCloseable, Listener {
    private final Plugin core;
    private final Server server;
    private final int queueCapacity;
    private final ThreadPoolExecutor workers;
    private final Map<Plugin, Set<Scope>> owners = new IdentityHashMap<>();
    private final Map<Plugin, BukkitTask> disabling = new IdentityHashMap<>();
    private final Set<Listener> registeredListeners = Collections.newSetFromMap(new IdentityHashMap<>());
    private volatile boolean closed;

    public BukkitSchedulerService(Plugin core, int queueCapacity) {
        this.core = Objects.requireNonNull(core);
        this.server = core.getServer();
        this.queueCapacity = queueCapacity;
        workers = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(queueCapacity),
                Thread.ofPlatform().daemon().name("PandaCore-worker-", 1).factory());
    }

    public void start() {
        requireServerThread();
        server.getPluginManager().registerEvents(this, core);
    }

    @Override
    public TaskScope openScope(Plugin owner) {
        requireServerThread();
        Objects.requireNonNull(owner, "owner");
        if (closed || !core.isEnabled()) {
            throw new RejectedExecutionException("PandaCore scheduler is shutting down");
        }
        if (!owner.isEnabled() || disabling.containsKey(owner)) {
            throw new RejectedExecutionException("Plugin is disabled or disabling: " + owner.getName());
        }
        Scope scope = new Scope(owner);
        owners.computeIfAbsent(owner, ignored -> new HashSet<>()).add(scope);
        return scope;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPluginDisable(PluginDisableEvent event) {
        Plugin owner = event.getPlugin();
        if (owner == core) {
            close();
            return;
        }
        // Bukkit fires the event before disabling the plugin. Prevent reopening inside the event.
        disabling.computeIfAbsent(owner, plugin ->
                server.getScheduler().runTask(core, () -> disabling.remove(plugin)));
        Set<Scope> scopes = owners.remove(owner);
        if (scopes != null) {
            scopes.forEach(Scope::close);
        }
    }

    @Override
    public void close() {
        requireServerThread();
        if (closed) {
            return;
        }
        closed = true;
        HandlerList.unregisterAll(this);
        List<Scope> scopes = owners.values().stream().flatMap(Set::stream).toList();
        owners.clear();
        scopes.forEach(Scope::close);
        disabling.values().forEach(BukkitTask::cancel);
        disabling.clear();
        workers.shutdownNow();
    }

    private void requireServerThread() {
        if (!server.isPrimaryThread()) {
            throw new IllegalStateException("PandaCore scheduler operations require the server thread");
        }
    }

    private static final class Pending {
        private FutureTask<Void> worker;
        private BukkitTask callback;
    }

    private final class Scope implements TaskScope {
        private final Plugin owner;
        private final Set<Pending> pending = new HashSet<>();
        private final Set<Listener> listeners = Collections.newSetFromMap(new IdentityHashMap<>());
        private volatile boolean closed;

        private Scope(Plugin owner) {
            this.owner = owner;
        }

        @Override
        public void runLater(long delayTicks, Runnable callback) {
            requireOpen();
            Objects.requireNonNull(callback, "callback");
            if (delayTicks < 0) {
                throw new IllegalArgumentException("delayTicks must be nonnegative");
            }
            Pending task = new Pending();
            synchronized (this) {
                scheduleCallback(task, delayTicks, callback);
                pending.add(task);
            }
        }

        @Override
        public <T> void submit(Callable<T> work, BiConsumer<? super T, ? super Throwable> completion) {
            requireOpen();
            Objects.requireNonNull(work, "work");
            Objects.requireNonNull(completion, "completion");
            Pending task = new Pending();
            task.worker = new FutureTask<>(() -> {
                runWorker(task, work, completion);
                return null;
            });
            synchronized (this) {
                pending.add(task);
                try {
                    workers.execute(task.worker);
                } catch (RejectedExecutionException full) {
                    pending.remove(task);
                    throw new RejectedExecutionException("PandaCore worker queue is full (capacity "
                            + queueCapacity + ")", full);
                }
            }
        }

        private <T> void runWorker(Pending task, Callable<T> work,
                                   BiConsumer<? super T, ? super Throwable> completion) {
            // An interrupted job can release the worker before close removes all queued jobs.
            if (closed || BukkitSchedulerService.this.closed) {
                return;
            }
            T result;
            try {
                result = work.call();
            } catch (Throwable failure) {
                postCompletion(task, () -> completion.accept(null, failure));
                return;
            }
            T value = result;
            postCompletion(task, () -> completion.accept(value, null));
        }

        private synchronized void postCompletion(Pending task, Runnable callback) {
            if (closed || BukkitSchedulerService.this.closed) {
                return;
            }
            try {
                scheduleCallback(task, 0, callback);
            } catch (IllegalPluginAccessException disablingCore) {
                // Bukkit can stop accepting PandaCore tasks as the server disables the plugin.
                pending.remove(task);
            }
        }

        private void scheduleCallback(Pending task, long delayTicks, Runnable callback) {
            task.callback = server.getScheduler().runTaskLater(core, () -> {
                if (removePending(task) && owner.isEnabled()) {
                    callback.run();
                }
            }, delayTicks);
        }

        private synchronized boolean removePending(Pending task) {
            return pending.remove(task);
        }

        @Override
        public void registerListener(Listener listener) {
            requireOpen();
            Objects.requireNonNull(listener, "listener");
            if (!registeredListeners.add(listener)) {
                throw new IllegalArgumentException("Listener instance already belongs to a PandaCore scope");
            }
            try {
                server.getPluginManager().registerEvents(listener, owner);
                listeners.add(listener);
            } catch (RuntimeException | Error failure) {
                HandlerList.unregisterAll(listener);
                registeredListeners.remove(listener);
                throw failure;
            }
        }

        @Override
        public void close() {
            requireServerThread();
            List<Pending> cancelled;
            synchronized (this) {
                if (closed) {
                    return;
                }
                closed = true;
                cancelled = new ArrayList<>(pending);
                pending.clear();
            }
            for (Pending task : cancelled) {
                if (task.worker != null) {
                    task.worker.cancel(true);
                    workers.remove(task.worker);
                }
                if (task.callback != null) {
                    task.callback.cancel();
                }
            }
            for (Listener listener : listeners) {
                HandlerList.unregisterAll(listener);
                registeredListeners.remove(listener);
            }
            listeners.clear();
            Set<Scope> scopes = owners.get(owner);
            if (scopes != null && scopes.remove(this) && scopes.isEmpty()) {
                owners.remove(owner);
            }
        }

        private void requireOpen() {
            requireServerThread();
            if (closed || BukkitSchedulerService.this.closed || !owner.isEnabled()) {
                throw new RejectedExecutionException("PandaCore scope is closed for " + owner.getName());
            }
        }
    }
}
