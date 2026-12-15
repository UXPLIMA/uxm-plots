package com.uxplima.plots.domain.world;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

@NullMarked
public enum Surface {
    FLOOR,

    WALL,

    BORDER,

    GROUND;

    public boolean canBuryABuild() {
        return this == GROUND;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String kind() {
        return id();
    }

    public static Optional<Surface> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (Surface surface : values()) {
            if (surface.name().equals(wanted)) {
                return Optional.of(surface);
            }
        }
        return Optional.empty();
    }
}
