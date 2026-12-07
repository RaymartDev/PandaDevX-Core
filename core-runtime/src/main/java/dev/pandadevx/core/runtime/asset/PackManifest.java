package dev.pandadevx.core.runtime.asset;

import java.nio.file.Path;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/** Immutable description of one compiled resource pack revision. The revision is its SHA-1. */
public record PackManifest(String sha1, long sizeBytes, int packFormat, List<String> entries, Path archive) {
    private static final Pattern SHA1_HEX = Pattern.compile("[0-9a-f]{40}");

    public PackManifest {
        Objects.requireNonNull(sha1, "sha1");
        if (!SHA1_HEX.matcher(sha1).matches()) {
            throw new IllegalArgumentException("SHA-1 must be 40 lowercase hex characters: " + sha1);
        }
        if (sizeBytes <= 0) {
            throw new IllegalArgumentException("Pack size must be positive");
        }
        entries = List.copyOf(Objects.requireNonNull(entries, "entries"));
        Objects.requireNonNull(archive, "archive");
    }

    /** Raw 20-byte digest for resource pack requests. */
    public byte[] sha1Bytes() {
        return HexFormat.of().parseHex(sha1);
    }
}
