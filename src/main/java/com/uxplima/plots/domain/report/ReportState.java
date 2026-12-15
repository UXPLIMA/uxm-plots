package com.uxplima.plots.domain.report;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public enum ReportState {
    OPEN,

    VALID,

    CLEANED,

    UNFOUNDED;

    public boolean isOpen() {
        return this == OPEN;
    }

    public boolean paysTheReporter() {
        return this == VALID || this == CLEANED;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<ReportState> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (ReportState state : values()) {
            if (state.name().equals(wanted)) {
                return Optional.of(state);
            }
        }
        return Optional.empty();
    }
}
