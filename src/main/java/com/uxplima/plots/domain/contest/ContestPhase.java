package com.uxplima.plots.domain.contest;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public enum ContestPhase {
    ANNOUNCED,

    BUILDING,

    LOCKED,

    JUDGING,

    CLOSED;

    public boolean entriesAreOpen() {
        return this == BUILDING;
    }

    public boolean entriesAreFrozen() {
        return this == LOCKED || this == JUDGING;
    }

    public boolean acceptsEntries() {
        return this == BUILDING;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<ContestPhase> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (ContestPhase phase : values()) {
            if (phase.name().equals(wanted)) {
                return Optional.of(phase);
            }
        }
        return Optional.empty();
    }
}
