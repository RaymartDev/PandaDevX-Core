package dev.pandadevx.core.runtime;

import dev.pandadevx.core.api.PandaCore;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PandaCoreRuntimeTest {
    private final PandaCoreRuntime runtime = new PandaCoreRuntime(new RuntimeSettings(16), owner -> {
        throw new AssertionError("Lifecycle tests do not schedule work");
    });
    private final List<String> released = new ArrayList<>();
    private final AtomicReference<PandaCore> provider = new AtomicReference<>();

    @Test
    void failureWithinStageReleasesItsResourcesBeforeEarlierStages() {
        IllegalStateException startupFailure = new IllegalStateException("second stage failed");
        IllegalStateException cleanupFailure = new IllegalStateException("second cleanup failed");
        var thrown = assertThrows(IllegalStateException.class, () -> runtime.start(
                onClose -> onClose.accept(() -> released.add("first")),
                onClose -> {
                    onClose.accept(() -> {
                        released.add("second");
                        throw cleanupFailure;
                    });
                    throw startupFailure;
                },
                onClose -> provider.set(runtime)));

        runtime.close();
        runtime.close();
        assertSame(startupFailure, thrown);
        assertSame(cleanupFailure, thrown.getSuppressed()[0]);
        assertNull(provider.get());
        assertEquals(List.of("second", "first"), released);
    }

    @Test
    void failedPublicationWithdrawsPartiallyPublishedProvider() {
        assertThrows(IllegalStateException.class, () -> runtime.start(onClose -> {
            onClose.accept(() -> provider.set(null));
            provider.set(runtime);
            throw new IllegalStateException("registration failed after publication");
        }));

        assertNull(provider.get());
    }

    @Test
    void successfulShutdownWithdrawsProviderBeforeClosingResources() {
        runtime.start(onClose -> onClose.accept(() -> {
            assertNull(provider.get());
            released.add("resource");
        }), onClose -> {
            onClose.accept(() -> provider.set(null));
            provider.set(runtime);
        });

        assertSame(runtime, provider.get());
        runtime.close();
        runtime.close();
        assertEquals(List.of("resource"), released);
    }
}
