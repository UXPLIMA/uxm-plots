package com.uxplima.plots.domain.personality;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public enum Kind {
    MUSIC,

    AMBIENCE,

    TIME,

    WEATHER,

    HOLOGRAM;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Kind> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (Kind kind : values()) {
            if (kind.name().equals(wanted)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}
