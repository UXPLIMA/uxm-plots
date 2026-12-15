package com.uxplima.plots.domain.network;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public enum Change {
    PLOT,

    VOTE,

    CONTEST,

    PURSE;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Change> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (Change change : values()) {
            if (change.name().equals(wanted)) {
                return Optional.of(change);
            }
        }
        return Optional.empty();
    }
}
