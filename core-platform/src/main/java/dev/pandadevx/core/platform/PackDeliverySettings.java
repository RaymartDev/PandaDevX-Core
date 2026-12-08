package dev.pandadevx.core.platform;

import java.net.URI;
import java.util.Locale;
import java.util.Objects;

/**
 * Immutable external resource pack delivery settings loaded from {@code config.yml}.
 * Supports an optional {@code {sha1}} placeholder in {@code url} that resolves to the compiled revision SHA-1.
 */
public record PackDeliverySettings(boolean enabled, String url, String prompt, boolean required) {
    public static final PackDeliverySettings DISABLED = new PackDeliverySettings(false, "", "", false);
    private static final String SHA1_PLACEHOLDER = "{sha1}";
    private static final String DUMMY_SHA1 = "0".repeat(40);

    public PackDeliverySettings {
        url = Objects.requireNonNull(url, "url").strip();
        prompt = Objects.requireNonNull(prompt, "prompt");
        if (enabled && url.isEmpty()) {
            throw new IllegalArgumentException("pack.url must be a non-empty http:// or https:// URL when pack.enabled is true");
        }
        if (!url.isEmpty()) {
            validateUrl(url);
        }
    }

    /** Resolves the external download URL for the given compiled pack revision SHA-1. */
    public String resolveUrl(String sha1) {
        Objects.requireNonNull(sha1, "sha1");
        if (sha1.isBlank()) {
            throw new IllegalArgumentException("sha1 must not be blank");
        }
        return url.replace(SHA1_PLACEHOLDER, sha1);
    }

    /** Returns the configured prompt text, or {@code null} when blank so Minecraft uses its default prompt. */
    public String nullablePrompt() {
        return prompt.isBlank() ? null : prompt;
    }

    private static void validateUrl(String candidate) {
        for (int i = 0; i < candidate.length(); i++) {
            char ch = candidate.charAt(i);
            if (Character.isWhitespace(ch) || Character.isISOControl(ch)) {
                throw new IllegalArgumentException("pack.url must not contain whitespace or control characters");
            }
        }
        String sample = candidate.replace(SHA1_PLACEHOLDER, DUMMY_SHA1);
        URI uri;
        try {
            uri = URI.create(sample);
        } catch (IllegalArgumentException failure) {
            throw new IllegalArgumentException("pack.url is not a valid URI: " + failure.getMessage(), failure);
        }
        String scheme = uri.getScheme();
        if (scheme == null) {
            throw new IllegalArgumentException("pack.url must use http:// or https://");
        }
        String normalizedScheme = scheme.toLowerCase(Locale.ROOT);
        if (!"http".equals(normalizedScheme) && !"https".equals(normalizedScheme)) {
            throw new IllegalArgumentException("pack.url must use http:// or https://, got '" + scheme + "'");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("pack.url must include a valid host");
        }
    }
}
