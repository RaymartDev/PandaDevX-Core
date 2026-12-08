package dev.pandadevx.core.runtime;

import dev.pandadevx.core.api.AssetService;
import dev.pandadevx.core.api.ItemIdentityStore;
import dev.pandadevx.core.api.ItemService;
import dev.pandadevx.core.api.PandaCore;
import dev.pandadevx.core.api.SchedulerService;
import dev.pandadevx.core.api.TextService;
import dev.pandadevx.core.api.VirtualDisplayService;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.function.Consumer;

/** One enable cycle, owned by the server thread. */
public final class PandaCoreRuntime implements PandaCore, AutoCloseable {
    @FunctionalInterface
    public interface StartupStage {
        /** Record each resource's cleanup as soon as the resource is acquired. */
        void start(Consumer<Runnable> onClose);
    }

    private enum State { NEW, STARTING, RUNNING, CLOSED }

    private final Deque<Runnable> cleanup = new ArrayDeque<>();
    private final RuntimeSettings settings;
    private final SchedulerService scheduler;
    private final TextService text;
    private final ItemIdentityStore itemIdentity;
    private final VirtualDisplayService virtualDisplays;
    private final AssetService assets;
    private final ItemService items;
    private State state = State.NEW;

    public PandaCoreRuntime(RuntimeSettings settings, SchedulerService scheduler, TextService text,
                            ItemIdentityStore itemIdentity, VirtualDisplayService virtualDisplays,
                            AssetService assets, ItemService items) {
        this.settings = Objects.requireNonNull(settings);
        this.scheduler = Objects.requireNonNull(scheduler);
        this.text = Objects.requireNonNull(text);
        this.itemIdentity = Objects.requireNonNull(itemIdentity);
        this.virtualDisplays = Objects.requireNonNull(virtualDisplays);
        this.assets = Objects.requireNonNull(assets);
        this.items = Objects.requireNonNull(items);
    }

    public RuntimeSettings settings() {
        return settings;
    }

    @Override
    public SchedulerService scheduler() {
        return scheduler;
    }

    @Override
    public TextService text() {
        return text;
    }

    @Override
    public ItemIdentityStore itemIdentity() {
        return itemIdentity;
    }

    @Override
    public VirtualDisplayService virtualDisplays() {
        return virtualDisplays;
    }

    @Override
    public AssetService assets() {
        return assets;
    }

    @Override
    public ItemService items() {
        return items;
    }

    public void start(StartupStage... stages) {
        if (state != State.NEW) {
            throw new IllegalStateException("Cannot start PandaCore runtime in state " + state);
        }
        state = State.STARTING;
        try {
            for (StartupStage stage : stages) {
                stage.start(cleanup::push);
                if (state == State.CLOSED) {
                    throw new IllegalStateException("PandaCore was disabled during startup");
                }
            }
            state = State.RUNNING;
        } catch (RuntimeException | Error failure) {
            releaseResources(failure);
            throw failure;
        }
    }

    @Override
    public void close() {
        Throwable failure = releaseResources(null);
        if (failure instanceof RuntimeException exception) {
            throw exception;
        }
        if (failure instanceof Error error) {
            throw error;
        }
    }

    private Throwable releaseResources(Throwable failure) {
        state = State.CLOSED;
        while (!cleanup.isEmpty()) {
            try {
                cleanup.pop().run();
            } catch (RuntimeException | Error cleanupFailure) {
                if (failure == null) {
                    failure = cleanupFailure;
                } else if (failure != cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
            }
        }
        return failure;
    }
}
