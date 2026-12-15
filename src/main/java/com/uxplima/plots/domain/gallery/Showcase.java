package com.uxplima.plots.domain.gallery;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

@NullMarked
public enum Showcase {
    PINNED,

    SPONSORED;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Showcase> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (Showcase row : values()) {
            if (row.name().equals(wanted)) {
                return Optional.of(row);
            }
        }
        return Optional.empty();
    }
}
