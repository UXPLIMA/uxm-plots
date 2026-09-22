package com.uxplima.plots.domain.merge;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotCoordinates;

/**
 * Which neighbour a merge reaches for.
 *
 * <p>Named by compass rather than by an id somebody has to type, because a player standing on a plot knows
 * which way north is and does not know which plot is at {@code -3;4}.
 *
 * <p>The directions are the grid's, and the grid's z grows southward the way Minecraft's does. Getting that
 * backwards is a plot merged with the wrong neighbour, which looks exactly like a plugin that does not
 * work, so it is settled here and tested rather than worked out at each call site.
 */
public enum Side {

    /** Towards lower z. */
    NORTH(0, -1),

    /** Towards higher z. */
    SOUTH(0, 1),

    /** Towards higher x. */
    EAST(1, 0),

    /** Towards lower x. */
    WEST(-1, 0);

    private final int alongX;
    private final int alongZ;

    Side(int alongX, int alongZ) {
        this.alongX = alongX;
        this.alongZ = alongZ;
    }

    /** The plot next door this way. */
    public PlotCoordinates from(PlotCoordinates plot) {
        Objects.requireNonNull(plot, "plot");
        return new PlotCoordinates(plot.x() + alongX, plot.z() + alongZ);
    }

    /** The id a player types. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Read what a player typed, or nothing when it is not a direction. */
    public static Optional<Side> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (Side side : values()) {
            // The whole word, or the single letter somebody types in a hurry. Nothing in between: "so"
            // would be south today and ambiguous the day somebody adds a direction starting with so.
            if (side.name().equals(wanted)
                    || (wanted.length() == 1 && side.name().startsWith(wanted))) {
                return Optional.of(side);
            }
        }
        return Optional.empty();
    }
}
