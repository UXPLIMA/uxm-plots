package com.uxplima.plots.domain.contest;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public enum Afterwards {
    RETURN_TO_THE_POOL,

    LEAVE_WITH_THE_ENTRANT;

    public static final Afterwards DEFAULT = RETURN_TO_THE_POOL;

    public String id() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static Optional<Afterwards> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        for (Afterwards each : values()) {
            if (each.name().equals(wanted)) {
                return Optional.of(each);
            }
        }
        return Optional.empty();
    }
}
