package com.uxplima.plots.domain.contest;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * How often a contest comes round again.
 *
 * <p>Three answers and no cron. An operator who wants a build contest every Saturday wants to write
 * "weekly", and a plugin that asked them for {@code 0 0 * * 6} instead is a plugin whose contest schedule
 * gets written once and never touched again.
 */
public enum Repeat {

    /** It happens once and then it is history. */
    ONCE(Duration.ZERO),

    /** Every seven days from the announcement. */
    WEEKLY(Duration.ofDays(7L)),

    /**
     * Every twenty eight days.
     *
     * <p>Four weeks rather than a calendar month, on purpose. A calendar month moves the day of the week
     * every time, so a contest that opened on a Saturday opens on a Tuesday three months later and the
     * server that built its weekend around it stops turning up. Twenty eight days keeps the day.
     */
    MONTHLY(Duration.ofDays(28L));

    private final Duration every;

    Repeat(Duration every) {
        this.every = every;
    }

    /** How long between one run and the next, or nothing when there is no next. */
    public Optional<Duration> every() {
        return every.isZero() ? Optional.empty() : Optional.of(every);
    }

    /** The id a file writes, which is the name lowered. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Read what a file wrote, or nothing when it names no shape. */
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
