package com.uxplima.plots.adapter.outbound;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.Objects;

public final class ReadableDates {

    private ReadableDates() {}

    public static String day(Instant when, Locale reader, ZoneId zone) {
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(Objects.requireNonNull(reader, "reader"))
                .withZone(Objects.requireNonNull(zone, "zone"))
                .format(Objects.requireNonNull(when, "when"));
    }

    public static String moment(Instant when, Locale reader, ZoneId zone) {
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withLocale(Objects.requireNonNull(reader, "reader"))
                .withZone(Objects.requireNonNull(zone, "zone"))
                .format(Objects.requireNonNull(when, "when"));
    }
}
