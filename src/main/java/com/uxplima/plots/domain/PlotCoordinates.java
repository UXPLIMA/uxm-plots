package com.uxplima.plots.domain;

import org.jspecify.annotations.NullMarked;

/**
 * Where a plot sits on the grid, counted in plots rather than in blocks.
 *
 * <p>The pair is the plot's identity for the life of the world. It is arithmetic and not a look-up: a block
 * position divides down to exactly one of these, so asking which plot covers a block costs no query and no
 * cache. Everything a plot owns keys off this and never off its name, because a name changes and this does
 * not.
 *
 * @param x the column, which grows east
 * @param z the row, which grows south
 */
@NullMarked
public record PlotCoordinates(int x, int z) {

    /** The plot one step north of this one. */
    public PlotCoordinates north() {
        return new PlotCoordinates(x, z - 1);
    }

    /** The plot one step south of this one. */
    public PlotCoordinates south() {
        return new PlotCoordinates(x, z + 1);
    }

    /** The plot one step west of this one. */
    public PlotCoordinates west() {
        return new PlotCoordinates(x - 1, z);
    }

    /** The plot one step east of this one. */
    public PlotCoordinates east() {
        return new PlotCoordinates(x + 1, z);
    }

    /**
     * Whether {@code other} shares an edge with this plot.
     *
     * <p>A corner is not adjacent. Two plots that meet only at a corner have no boundary to remove, so a
     * merge across one would leave a hole.
     */
    public boolean touches(PlotCoordinates other) {
        int dx = Math.abs(x - other.x);
        int dz = Math.abs(z - other.z);
        return dx + dz == 1;
    }

    /**
     * How many plots away {@code other} is, counted along the grid rather than as the crow flies.
     *
     * <p>This is what "the nearest free plot" means on a square grid: a player standing on a road walks
     * along it, not through the plots beside it.
     */
    public int distanceTo(PlotCoordinates other) {
        return Math.abs(x - other.x) + Math.abs(z - other.z);
    }

    @Override
    public String toString() {
        return x + ";" + z;
    }
}
