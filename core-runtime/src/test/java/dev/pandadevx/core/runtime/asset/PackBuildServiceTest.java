package dev.pandadevx.core.runtime.asset;

import dev.pandadevx.core.api.AssetService.AssetSnapshot;
import dev.pandadevx.core.api.AssetService.TextureAsset;
import dev.pandadevx.core.api.NamespacedKeys;
import dev.pandadevx.core.api.TaskScope;
import dev.pandadevx.core.runtime.minecraft.v1_21_11.ResourcePackFormat;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import org.bukkit.NamespacedKey;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackBuildServiceTest {
    @TempDir
    Path tempDir;

    private final ManualWorkerScope scope = new ManualWorkerScope();
    private final List<Runnable> cleanup = new ArrayList<>();

    @AfterEach
    void shutdown() {
        scope.executor.shutdownNow();
    }

    @Test
    void compilesOnWorkerThreadAndPublishesManifestOnCompletion() throws Exception {
        PackBuildService packs = started();
        AtomicReference<PackManifest> delivered = new AtomicReference<>();

        packs.rebuild(ResourcePackCompilerTest.sampleSnapshot(false), (manifest, failure) -> {
            assertNull(failure);
            delivered.set(manifest);
        });
        assertTrue(packs.current().isEmpty(), "nothing is published before the completion runs");

        scope.runAll();
        assertNotEquals(Thread.currentThread().getName(), scope.workerThreadNames.getFirst());
        assertNotNull(delivered.get());
        assertSame(delivered.get(), packs.current().orElseThrow());
    }

    @Test
    void newerRebuildSupersedesOlderCompletion() throws Exception {
        PackBuildService packs = started();
        List<PackManifest> delivered = new ArrayList<>();

        packs.rebuild(ResourcePackCompilerTest.sampleSnapshot(false), (manifest, failure) -> delivered.add(manifest));
        NamespacedKey extra = NamespacedKeys.parse("example:item/extra");
        AssetSnapshot changed = new AssetSnapshot(
                Map.of(extra, new TextureAsset(extra, ResourcePackCompilerTest.png(16, 16, 0x00FF00))),
                Map.of(), Map.of());
        packs.rebuild(changed, (manifest, failure) -> delivered.add(manifest));

        scope.runAll();
        assertEquals(1, delivered.size());
        assertTrue(delivered.getFirst().entries().contains("assets/example/textures/item/extra.png"));
        assertSame(delivered.getFirst(), packs.current().orElseThrow());
    }

    @Test
    void failedBuildKeepsPreviousManifestAndReportsFailure() throws Exception {
        PackBuildService packs = started();
        packs.rebuild(ResourcePackCompilerTest.sampleSnapshot(false), (manifest, failure) -> { });
        scope.runAll();
        PackManifest previous = packs.current().orElseThrow();

        NamespacedKey broken = NamespacedKeys.parse("example:item/broken");
        byte[] corrupt = ResourcePackCompilerTest.png(4, 4, 0);
        corrupt[corrupt.length - 20] ^= 0x01;
        AtomicReference<Throwable> reported = new AtomicReference<>();
        packs.rebuild(new AssetSnapshot(Map.of(broken, new TextureAsset(broken, corrupt)), Map.of(), Map.of()),
                (manifest, failure) -> reported.set(failure));
        scope.runAll();

        assertNotNull(reported.get());
        assertSame(previous, packs.current().orElseThrow());
    }

    @Test
    void closeDiscardsLateCompletionAndClosesScope() throws Exception {
        PackBuildService packs = started();
        List<PackManifest> delivered = new ArrayList<>();
        packs.rebuild(ResourcePackCompilerTest.sampleSnapshot(false), (manifest, failure) -> delivered.add(manifest));

        cleanup.forEach(Runnable::run);
        scope.runAll();

        assertTrue(scope.closed);
        assertTrue(delivered.isEmpty());
        assertTrue(packs.current().isEmpty());
        assertThrows(IllegalStateException.class,
                () -> packs.rebuild(ResourcePackCompilerTest.sampleSnapshot(false), (manifest, failure) -> { }));
    }

    private PackBuildService started() {
        PackBuildService packs = new PackBuildService(new ResourcePackCompiler(new ResourcePackFormat()), tempDir);
        packs.start(scope, cleanup::add);
        return packs;
    }

    /** Runs submitted work on a real worker thread, then delivers completions when the test drains it. */
    private static final class ManualWorkerScope implements TaskScope {
        private final ExecutorService executor = Executors.newSingleThreadExecutor(
                runnable -> new Thread(runnable, "test-pack-worker"));
        private final List<Runnable> pending = new ArrayList<>();
        private final List<String> workerThreadNames = new ArrayList<>();
        private boolean closed;

        @Override
        public void runLater(long delayTicks, Runnable callback) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <T> void submit(Callable<T> work, BiConsumer<? super T, ? super Throwable> completion) {
            pending.add(() -> {
                T result = null;
                Throwable failure = null;
                try {
                    result = executor.submit(() -> {
                        synchronized (workerThreadNames) {
                            workerThreadNames.add(Thread.currentThread().getName());
                        }
                        return work.call();
                    }).get();
                } catch (ExecutionException wrapped) {
                    failure = wrapped.getCause();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    failure = interrupted;
                }
                // Deliver even after close so the test exercises the service's own stale-completion guard.
                completion.accept(result, failure);
            });
        }

        @Override
        public void registerListener(Listener listener) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void close() {
            closed = true;
        }

        void runAll() {
            List<Runnable> drained = new ArrayList<>(pending);
            pending.clear();
            drained.forEach(Runnable::run);
        }
    }
}
