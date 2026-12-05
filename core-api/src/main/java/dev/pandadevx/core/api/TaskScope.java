package dev.pandadevx.core.api;

import java.util.concurrent.Callable;
import java.util.function.BiConsumer;
import org.bukkit.event.Listener;

/**
 * Owns work and listener registrations until closed or until either plugin disables.
 * Call scope methods on the server thread. A closed scope rejects new registrations and work.
 */
public interface TaskScope extends AutoCloseable {
    /** Schedules a server-thread callback. A zero delay means the next scheduler tick. */
    void runLater(long delayTicks, Runnable callback);

    /**
     * Runs work off the server thread and delivers the result or failure on the server thread.
     * On success the failure argument is null. On failure the result argument is null.
     * Throws RejectedExecutionException immediately if the queue is full or the scope is closed.
     */
    <T> void submit(Callable<T> work, BiConsumer<? super T, ? super Throwable> completion);

    /**
     * Registers a listener with its normal Bukkit event thread semantics.
     * Use a listener instance dedicated to this registration.
     */
    void registerListener(Listener listener);

    /**
     * Cancels pending callbacks, unregisters listeners, and requests worker interruption.
     * Work that ignores interruption may finish, but its completion is discarded.
     * Closing again has no effect.
     */
    @Override
    void close();
}
