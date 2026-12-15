package com.uxplima.plots.domain.contest;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;

public record FreshPlots(String world, PlotCoordinates from, PlotCoordinates to, Afterwards afterwards) {

    private static final int TOO_MANY = 10_000;

    public FreshPlots {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(afterwards, "afterwards");
        if (world.isBlank()) {
            throw new IllegalArgumentException("a pool of fresh plots has to say which world it is in");
        }
        if (size(from, to) > TOO_MANY) {
            throw new IllegalArgumentException("a pool of " + size(from, to)
                    + " plots is a typo rather than a contest: the corners are probably block coordinates and"
                    + " not plot coordinates");
        }
    }

    public List<PlotId> all() {
        List<PlotId> found = new ArrayList<>();
        for (int x = Math.min(from.x(), to.x()); x <= Math.max(from.x(), to.x()); x++) {
            for (int z = Math.min(from.z(), to.z()); z <= Math.max(from.z(), to.z()); z++) {
                found.add(PlotId.of(world, x, z));
            }
        }
        return List.copyOf(found);
    }

    public int size() {
        return (int) size(from, to);
    }

    public boolean holds(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return plot.world().equals(world) && between(plot.x(), from.x(), to.x()) && between(plot.z(), from.z(), to.z());
    }

    private static boolean between(int value, int one, int other) {
        return value >= Math.min(one, other) && value <= Math.max(one, other);
    }

    private static long size(PlotCoordinates from, PlotCoordinates to) {
        long wide = Math.abs((long) from.x() - to.x()) + 1L;
        long deep = Math.abs((long) from.z() - to.z()) + 1L;
        return wide * deep;
    }
}
