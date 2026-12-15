package com.uxplima.plots.domain;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record PlotId(String world, PlotCoordinates coordinates) {

    private static final char WORLD_SEPARATOR = ':';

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
