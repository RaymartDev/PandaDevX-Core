package dev.pandadevx.core.runtime;

import dev.pandadevx.core.platform.PackDeliverySettings;
import java.util.Objects;

/** Limits and feature configuration for one enable cycle. Capacity counts waiting worker tasks. */
public record RuntimeSettings(int workerQueueCapacity, PackDeliverySettings pack) {
    public RuntimeSettings(int workerQueueCapacity) {
        this(workerQueueCapacity, PackDeliverySettings.DISABLED);
    }

    public RuntimeSettings {
        if (workerQueueCapacity < 1 || workerQueueCapacity > 4096) {
            throw new IllegalArgumentException("expected a capacity from 1 to 4096, got " + workerQueueCapacity);
        }
        Objects.requireNonNull(pack, "pack");
    }
}
