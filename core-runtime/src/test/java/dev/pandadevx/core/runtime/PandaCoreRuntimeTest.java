package dev.pandadevx.core.runtime;

import dev.pandadevx.core.api.AssetService;
import dev.pandadevx.core.api.ItemIdentity;
import dev.pandadevx.core.api.ItemIdentityStore;
import dev.pandadevx.core.api.PandaCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PandaCoreRuntimeTest {
    private final PandaCoreRuntime runtime = new PandaCoreRuntime(new RuntimeSettings(16), owner -> {
        throw new AssertionError("Lifecycle tests do not schedule work");
    }, (player, template, placeholders) -> {
        throw new AssertionError("Lifecycle tests do not send messages");
    }, new ItemIdentityStore() {
        @Override
        public void write(ItemStack item, ItemIdentity identity) {
            throw new AssertionError("Lifecycle tests do not write item identity");
        }

        @Override
        public Optional<ItemIdentity> read(ItemStack item) {
            throw new AssertionError("Lifecycle tests do not read item identity");
        }
    }, owner -> {
        throw new AssertionError("Lifecycle tests do not open display scopes");
    }, new AssetService() {
        @Override
        public RegistrationState registrationState() {
            throw new AssertionError("Lifecycle tests do not query asset state");
        }

        @Override
        public Scope openScope(Plugin owner) {
            throw new AssertionError("Lifecycle tests do not open asset scopes");
        }

        @Override
        public AssetSnapshot seal() {
            throw new AssertionError("Lifecycle tests do not seal assets");
        }

        @Override
        public Optional<AssetSnapshot> snapshot() {
            throw new AssertionError("Lifecycle tests do not read asset snapshots");
        }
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
