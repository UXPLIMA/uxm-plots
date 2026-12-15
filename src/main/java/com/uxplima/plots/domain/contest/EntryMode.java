package com.uxplima.plots.domain.contest;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public enum EntryMode {
    OWN_PLOT,

    FRESH_PLOT;

    public String id() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static Optional<EntryMode> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        for (EntryMode mode : values()) {
            if (mode.name().equals(wanted)) {
                return Optional.of(mode);
            }
        }
        return Optional.empty();
    }
}
