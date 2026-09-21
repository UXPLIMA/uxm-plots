package com.uxplima.plots.domain;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * The name of one plot, everywhere: in a row, in a snapshot file, in an archive entry and in a contest
 * record.
 *
 * <p>It is the world plus the grid position and nothing else. A plot may carry a display name on top of
 * this, and that name may change hands, change spelling or go away; this does not. Every row keys off this,
 * so a rename never leaves a snapshot pointing at nothing.
 *
 * <p>Written down it is {@code world:x;z}, which survives a command argument, a file name and a column.
 *
 * @param world the world the plot is in, as the server names it
 * @param coordinates where it sits on that world's grid
 */
@NullMarked
public record PlotId(String world, PlotCoordinates coordinates) {

    /** What separates the world from the position when the id is written down. */
    private static final char WORLD_SEPARATOR = ':';

    /** What separates the two axes when the id is written down. */
    private static final char AXIS_SEPARATOR = ';';

    public PlotId {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(coordinates, "coordinates");
        if (world.isBlank()) {
            throw new IllegalArgumentException("a plot id names no world");
        }
        if (world.indexOf(WORLD_SEPARATOR) >= 0) {
            throw new IllegalArgumentException("a world name cannot hold '" + WORLD_SEPARATOR + "': " + world);
        }
    }

    public static PlotId of(String world, int x, int z) {
        return new PlotId(world, new PlotCoordinates(x, z));
    }

    public int x() {
        return coordinates.x();
    }

    public int z() {
        return coordinates.z();
    }

    /**
     * Read an id back out of text, or empty when the text is not one.
     *
     * <p>Empty rather than an exception, because the text usually came from a player typing a command and a
     * refusal is a message rather than a stack trace.
     */
    public static Optional<PlotId> parse(String text) {
        Objects.requireNonNull(text, "text");
        int worldEnd = text.lastIndexOf(WORLD_SEPARATOR);
        if (worldEnd <= 0 || worldEnd == text.length() - 1) {
            return Optional.empty();
        }
        String world = text.substring(0, worldEnd);
        String position = text.substring(worldEnd + 1);
        int axisEnd = position.indexOf(AXIS_SEPARATOR);
        if (axisEnd <= 0 || axisEnd == position.length() - 1) {
            return Optional.empty();
        }
        try {
            int x = Integer.parseInt(position.substring(0, axisEnd));
            int z = Integer.parseInt(position.substring(axisEnd + 1));
            return Optional.of(PlotId.of(world, x, z));
        } catch (NumberFormatException notAPosition) {
            return Optional.empty();
        }
    }

    /**
     * A file name that carries this id and holds no separator an operating system reads.
     *
     * <p>The colon is not a file name character on every platform and the semicolon reads badly in a shell,
     * so both become an underscore and the minus sign of a negative coordinate becomes an {@code n}. The
     * result is not parsed back: the file's own header carries the id it belongs to.
     */
    public String asFileName() {
        return world + '_' + axisFileName(x()) + '_' + axisFileName(z());
    }

    private static String axisFileName(int axis) {
        return axis < 0 ? "n" + Math.abs((long) axis) : Integer.toString(axis);
    }

    @Override
    public String toString() {
        return world + WORLD_SEPARATOR + x() + AXIS_SEPARATOR + z();
    }
}
