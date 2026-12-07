package dev.pandadevx.core.api;

import java.util.List;
import java.util.Objects;

/** Thrown when asset registration, path validation, or cross-reference validation fails. */
public final class AssetValidationException extends IllegalArgumentException {
    private final List<String> offendingKeys;

    public AssetValidationException(String message, String offendingKey) {
        this(message, offendingKey == null ? List.of() : List.of(offendingKey));
    }

    public AssetValidationException(String message, List<String> offendingKeys) {
        super(Objects.requireNonNull(message, "message"));
        this.offendingKeys = List.copyOf(Objects.requireNonNull(offendingKeys, "offendingKeys"));
    }

    /** Returns the offending asset keys or field references associated with this failure. */
    public List<String> offendingKeys() {
        return offendingKeys;
    }
}
