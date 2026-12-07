package dev.pandadevx.core.runtime.asset;

import dev.pandadevx.core.api.AssetService.AssetSnapshot;
import dev.pandadevx.core.api.TaskScope;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Runs pack compilation on the bounded worker and publishes the latest successful manifest.
 * Call {@link #start}, {@link #rebuild} and {@link #close} on the server thread. {@link #current()} is safe from
 * any thread. A newer rebuild supersedes an older one, and completions arriving after close are discarded.
 */
public final class PackBuildService implements AutoCloseable {
    private final ResourcePackCompiler compiler;
    private final Path outputDirectory;
    private final AtomicReference<PackManifest> current = new AtomicReference<>();
    private TaskScope scope;
    private long generation;
    private boolean closed;

    public PackBuildService(ResourcePackCompiler compiler, Path outputDirectory) {
        this.compiler = Objects.requireNonNull(compiler, "compiler");
        this.outputDirectory = Objects.requireNonNull(outputDirectory, "outputDirectory");
    }

    /** Takes ownership of the worker scope and records its cleanup. */
    public void start(TaskScope workerScope, Consumer<Runnable> onClose) {
        Objects.requireNonNull(onClose, "onClose");
        if (scope != null || closed) {
            throw new IllegalStateException("Pack build service already started");
        }
        scope = Objects.requireNonNull(workerScope, "workerScope");
        onClose.accept(this::close);
    }

    /** The most recently published pack revision, if any build has succeeded. */
    public Optional<PackManifest> current() {
        return Optional.ofNullable(current.get());
    }

    /**
     * Compiles the snapshot off the server thread. On success the manifest replaces {@link #current()} unless
     * a newer rebuild was requested meanwhile. The completion runs on the server thread with either the manifest
     * or the failure; superseded or post-close completions are not delivered.
     */
    public void rebuild(AssetSnapshot snapshot, BiConsumer<? super PackManifest, ? super Throwable> completion) {
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(completion, "completion");
        if (scope == null || closed) {
            throw new IllegalStateException("Pack build service is not running");
        }
        long requested = ++generation;
        scope.submit(() -> compiler.write(snapshot, outputDirectory), (manifest, failure) -> {
            if (closed || requested != generation) {
                return;
            }
            if (failure == null) {
                current.set(manifest);
            }
            completion.accept(manifest, failure);
        });
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        current.set(null);
        if (scope != null) {
            scope.close();
        }
    }
}
