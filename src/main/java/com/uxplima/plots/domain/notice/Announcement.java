package com.uxplima.plots.domain.notice;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public enum Announcement {
    CONTEST_ANNOUNCED,

    JUDGING_OPENED,

    CONTEST_RESULT,

    REPORT_FILED,

    REPORT_DECIDED,

    PLOT_CLAIMED,

    PLOT_SOLD;

    public String id() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static Optional<Announcement> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        for (Announcement each : values()) {
            if (each.name().equals(wanted)) {
                return Optional.of(each);
            }
        }
        return Optional.empty();
    }
}
