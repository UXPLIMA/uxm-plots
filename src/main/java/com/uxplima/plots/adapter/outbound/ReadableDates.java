package com.uxplima.plots.adapter.outbound;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.Objects;

/**
 * A moment as its reader writes one: in their language, in the server's zone.
 *
 * <p>What an {@link Instant} prints on its own is {@code 2026-09-23T07:34:21.889336079Z}, and that is what the
 * info page, the picture list and a let plot's refusal showed a player. Nobody reads a date that way, and the Z
 * is not their time of day.
 */
public final class ReadableDates {

    private ReadableDates() {}

    /** The day alone, for something whose time of day nobody asks about: when a plot was claimed. */
    public static String day(Instant when, Locale reader, ZoneId zone) {
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(Objects.requireNonNull(reader, "reader"))
                .withZone(Objects.requireNonNull(zone, "zone"))
                .format(Objects.requireNonNull(when, "when"));
    }

    /** The day and the time, for two things on one day that are told apart by the hour. */
    public static String moment(Instant when, Locale reader, ZoneId zone) {
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withLocale(Objects.requireNonNull(reader, "reader"))
                .withZone(Objects.requireNonNull(zone, "zone"))
                .format(Objects.requireNonNull(when, "when"));
    }
}
