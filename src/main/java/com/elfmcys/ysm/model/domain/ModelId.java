package com.elfmcys.ysm.model.domain;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Canonical string identity of a model, matching upstream's {@code ModelId}.
 *
 * <p>Two accepted shapes:</p>
 * <ul>
 *   <li>{@code hash:<64 lowercase hex>} — the content-addressed form. This is the canonical mapping
 *       of the local {@link Hash256} and is what the manifest writer emits today;</li>
 *   <li>{@code <namespace>/<name>} with an optional {@code @<version>} suffix — the named form used
 *       by packs that declare a stable human-readable identity.</li>
 * </ul>
 *
 * <p>The string is stored verbatim; no normalization is applied after validation. A hash form does
 * not assert authorship, only identity.</p>
 */
public final class ModelId implements Comparable<ModelId> {
    public static final int MAX_LENGTH = 194;
    public static final String HASH_PREFIX = "hash:";
    private static final Pattern HASH = Pattern.compile("hash:[0-9a-f]{64}");
    private static final Pattern NAME = Pattern.compile(
            "[a-zA-Z_-][0-9A-Za-z_-]{0,31}/[a-zA-Z_-][0-9A-Za-z_-]{0,31}");

    private final String text;
    private final String family;
    private final String version;

    private ModelId(String text, String family, String version) {
        this.text = text;
        this.family = family;
        this.version = version;
    }

    /** Canonical hash form of a content hash: {@code hash:<64 hex>}. */
    public static ModelId of(Hash256 hash) {
        Objects.requireNonNull(hash, "hash");
        return new ModelId(HASH_PREFIX + hash, null, null);
    }

    public static ModelId parse(String text) {
        if (text == null || text.isEmpty() || text.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("ModelId must contain 1 to 194 ASCII characters");
        }
        if (HASH.matcher(text).matches()) {
            return new ModelId(text, null, null);
        }
        var separator = text.indexOf('@');
        var family = separator < 0 ? text : text.substring(0, separator);
        if (!NAME.matcher(family).matches()) {
            throw new IllegalArgumentException("Invalid ModelId: " + text);
        }
        var version = separator < 0 ? null : text.substring(separator + 1);
        if (separator >= 0 && version.isEmpty()) {
            throw new IllegalArgumentException("ModelId version must not be empty: " + text);
        }
        return new ModelId(text, family, version);
    }

    /** True when this identity is the {@code hash:<hex>} form. */
    public boolean isHashForm() {
        return family == null;
    }

    /** The content hash when in hash form, otherwise empty. */
    public Optional<Hash256> hash() {
        return isHashForm()
                ? Optional.of(Hash256.parse(text.substring(HASH_PREFIX.length())))
                : Optional.empty();
    }

    /** {@code <namespace>/<name>} when in named form, otherwise empty. */
    public Optional<String> family() {
        return Optional.ofNullable(family);
    }

    public Optional<String> version() {
        return Optional.ofNullable(version);
    }

    @Override
    public String toString() {
        return text;
    }

    @Override
    public int compareTo(ModelId other) {
        return text.compareTo(other.text);
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof ModelId other && text.equals(other.text);
    }

    @Override
    public int hashCode() {
        return text.hashCode();
    }
}
