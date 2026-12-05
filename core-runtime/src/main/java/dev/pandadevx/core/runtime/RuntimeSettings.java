package dev.pandadevx.core.runtime;

/** Limits for one enable cycle. Capacity counts waiting worker tasks. */
public record RuntimeSettings(int workerQueueCapacity) {
    public RuntimeSettings {
        if (workerQueueCapacity < 1 || workerQueueCapacity > 4096) {
            throw new IllegalArgumentException("expected a capacity from 1 to 4096, got " + workerQueueCapacity);
        }
    }
}
