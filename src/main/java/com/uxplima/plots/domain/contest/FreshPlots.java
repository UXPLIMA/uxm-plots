package com.uxplima.plots.domain.contest;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;

/**
 * The ground a contest hands out, and what becomes of it.
 *
 * <p>A rectangle of plots rather than a list of ids. Thirty six plots is three lines here and thirty six
 * lines the other way, and the other way is thirty six chances to typo one into somebody's garden.
 *
 * <p>The order they are handed out in is the order they are walked: along x, then along z. That is not
 * arbitrary. Entrants who sign up together end up next to each other, which is what people want, and a
 * contest whose plots are handed out in a shuffled order leaves gaps that read as somebody having dropped
 * out.
 *
 * @param world the world the pool sits in, which is a plot world of this server
 * @param from one corner of the rectangle, in plot coordinates
 * @param to the other corner, which may be the same plot for a contest that takes one entry
 * @param afterwards what happens to a handed out plot once the contest is over
 */
public record FreshPlots(String world, PlotCoordinates from, PlotCoordinates to, Afterwards afterwards) {

    /** How many plots one rectangle may hold, past which the file is refused rather than read. */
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

    /** Every plot in the pool, in the order they are handed out. */
    public List<PlotId> all() {
        List<PlotId> found = new ArrayList<>();
        for (int x = Math.min(from.x(), to.x()); x <= Math.max(from.x(), to.x()); x++) {
            for (int z = Math.min(from.z(), to.z()); z <= Math.max(from.z(), to.z()); z++) {
                found.add(PlotId.of(world, x, z));
            }
        }
        return List.copyOf(found);
    }

    /** How many entries this pool can hold, which is what caps a contest that names no capacity. */
    public int size() {
        return (int) size(from, to);
    }

    /** Whether a plot is one of ours, which nothing has to walk the list to answer. */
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
