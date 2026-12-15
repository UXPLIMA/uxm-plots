package com.uxplima.plots.domain;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.NullMarked;

@NullMarked
public enum VisitPolicy {
    OPEN,

    TRUSTED,

    CLOSED;

    public static final VisitPolicy DEFAULT = OPEN;

    public static Optional<VisitPolicy> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (VisitPolicy policy : values()) {
            if (policy.name().equals(wanted)) {
                return Optional.of(policy);
            }
        }
        return Optional.empty();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean admits(Plot plot, UUID player) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(player, "player");
        if (plot.isOwner(player)) {
            return true;
        }
        if (plot.isBanned(player)) {
            return false;
        }
        return switch (this) {
            case OPEN -> true;
            case TRUSTED -> plot.isMember(player);
            case CLOSED -> false;
        };
    }
}
