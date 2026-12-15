package com.uxplima.plots.domain.merge;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotCoordinates;

public enum Side {
    NORTH(0, -1),

    SOUTH(0, 1),

    EAST(1, 0),

    WEST(-1, 0);

    private final int alongX;
    private final int alongZ;

    Side(int alongX, int alongZ) {
        this.alongX = alongX;
        this.alongZ = alongZ;
    }

    public PlotCoordinates from(PlotCoordinates plot) {
        Objects.requireNonNull(plot, "plot");
        return new PlotCoordinates(plot.x() + alongX, plot.z() + alongZ);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Side> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (Side side : values()) {
            if (side.name().equals(wanted)
                    || (wanted.length() == 1 && side.name().startsWith(wanted))) {
                return Optional.of(side);
            }
        }
        return Optional.empty();
    }
}
