package com.uxplima.plots.domain.work;

import java.util.Objects;

import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

/**
 * Where a block operation has got to.
 *
 * <p>A reset of a sixty four block plot is about half a million blocks, and doing that in one go is a
 * server that stops for a second. So the work is carried out a budget at a time and this holds the place
 * between budgets: which column, which height, and whether there is anything left.
 *
 * <p>It walks column by column rather than layer by layer. A column is one chunk's worth of neighbouring
 * blocks, so a budget of work touches a handful of chunks rather than every chunk in the plot, which is
 * what keeps a Folia region from being asked for blocks it does not own.
 *
 * <p>It is pure and it is the part of this that is easy to get wrong, which is why it is here rather than
 * inside the runner.
 */
@NullMarked
public final class BlockCursor {

    private final PlotBounds bounds;
    private final int lowestY;
    private final int highestY;

    private int x;
    private int z;
    private int y;
    private boolean finished;

    public BlockCursor(PlotBounds bounds, int lowestY, int highestY) {
        this.bounds = Objects.requireNonNull(bounds, "bounds");
        if (highestY < lowestY) {
            throw new IllegalArgumentException("the highest block " + highestY + " is below the lowest " + lowestY);
        }
        this.lowestY = lowestY;
        this.highestY = highestY;
        this.x = bounds.minX();
        this.z = bounds.minZ();
        this.y = lowestY;
    }

    /** Whether every block has been visited. */
    public boolean finished() {
        return finished;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int z() {
        return z;
    }

    /**
     * Step to the next block.
     *
     * <p>Up the column first, then along z, then along x. Called after the block at the current position
     * has been dealt with.
     */
    public void step() {
        if (finished) {
            return;
        }
        y++;
        if (y <= highestY) {
            return;
        }
        y = lowestY;
        z++;
        if (z <= bounds.maxZ()) {
            return;
        }
        z = bounds.minZ();
        x++;
        if (x > bounds.maxX()) {
            finished = true;
        }
    }

    /** How many blocks there are in total, which is what a progress line is measured against. */
    public long total() {
        return bounds.area() * (highestY - lowestY + 1L);
    }

    /** How many have been visited, counted from where the cursor is rather than kept as a tally. */
    public long done() {
        if (finished) {
            return total();
        }
        long columns = (long) (x - bounds.minX()) * bounds.depth() + (z - bounds.minZ());
        return columns * (highestY - lowestY + 1L) + (y - lowestY);
    }
}
