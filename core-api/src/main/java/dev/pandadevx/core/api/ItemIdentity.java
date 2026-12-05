package dev.pandadevx.core.api;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.NamespacedKey;

/** The registered type key and optional identity of an individual stack. */
public record ItemIdentity(NamespacedKey type, Optional<UUID> instanceId) {
    public ItemIdentity {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(instanceId, "instanceId");
    }
}
