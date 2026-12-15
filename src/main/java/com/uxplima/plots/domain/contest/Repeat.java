package com.uxplima.plots.domain.contest;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public enum Repeat {
    ONCE(Duration.ZERO),

    WEEKLY(Duration.ofDays(7L)),

    MONTHLY(Duration.ofDays(28L));

    private final Duration every;

    Repeat(Duration every) {
        this.every = every;
    }

    public Optional<Duration> every() {
        return every.isZero() ? Optional.empty() : Optional.of(every);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Repeat> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (Repeat shape : values()) {
            if (shape.name().equals(wanted)) {
                return Optional.of(shape);
            }
        }
        return Optional.empty();
    }
}
