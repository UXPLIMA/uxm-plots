package com.uxplima.plots.domain.work;

import java.util.Objects;

import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

/**
 * Where a block operation has got to.
 *
 * <p>A reset of a sixty four block plot is about half a million blocks, and doing that in one go is a
 * server that stops for a second. So the work is carried out a budget at a time and this holds the place
 * between budgets: which chunk, which column, which height, and whether there is anything left.
 *
 * <p><b>It walks one chunk at a time, and that is the whole point of it.</b> The batch that carries the
 * work is handed to the region that owns the block the cursor is standing on, and a batch that wandered
 * out of that chunk would be writing blocks a different thread owns. This cursor walked the plot in
 * strips before, down the full depth of the plot and then along, which crosses a chunk line every sixteen
 * blocks: a batch of twenty thousand touched four chunks and asked permission for one of them. Its own
 * comment said it touched a handful and that this was what kept Folia happy, which was the wrong way
 * round. A handful is the problem.
 *
 * <p>The order itself is {@link BlockWalk}, which is also what a snapshot counts along when it decodes
 * its runs. Two copies of one order is a plot rebuilt inside out the day one of them changes.
 *
 * <p>It is pure and it is the part of this that is easy to get wrong, which is why it is here rather than
 * inside the runner.
 */
@NullMarked
public final class BlockCursor {

    private final PlotBounds bounds;
    private final int lowestY;
    private final int highestY;

    private final int firstChunkX;
    private final int lastChunkX;
    private final int firstChunkZ;
    private final int lastChunkZ;

    private int chunkX;
    private int chunkZ;
    private int x;
    private int z;
    private int y;

    /**
     * How many blocks have been stepped past.
     *
     * <p>A tally rather than a sum worked out from the position. Walking chunk by chunk over a plot whose
     * edges cut chunks in half makes the position say nothing simple about how far along it is, and a
     * formula that was almost right would be a progress line that was almost right.
     */
    private long done;

    private boolean finished;

    public BlockCursor(PlotBounds bounds, int lowestY, int highestY) {
        this.bounds = Objects.requireNonNull(bounds, "bounds");
        if (highestY < lowestY) {
            throw new IllegalArgumentException("the highest block " + highestY + " is below the lowest " + lowestY);
        }
        this.lowestY = lowestY;
        this.highestY = highestY;
        this.firstChunkX = BlockWalk.chunkOf(bounds.minX());
        this.lastChunkX = BlockWalk.chunkOf(bounds.maxX());
        this.firstChunkZ = BlockWalk.chunkOf(bounds.minZ());
        this.lastChunkZ = BlockWalk.chunkOf(bounds.maxZ());
        this.chunkX = firstChunkX;
        this.chunkZ = firstChunkZ;
        this.x = startX();
        this.z = startZ();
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

    /** The chunk the cursor is standing in, which is what a batch may not leave. */
    public int chunkX() {
        return chunkX;
    }

    public int chunkZ() {
        return chunkZ;
    }

    /**
     * Step to the next block.
     *
     * <p>Up the column, then along z, then along x, and only then into the next chunk. Called after the
     * block at the current position has been dealt with.
     */
    public void step() {
        if (finished) {
            return;
        }
        done++;
        y++;
        if (y <= highestY) {
            return;
        }
        y = lowestY;
        z++;
        if (z <= endZ()) {
            return;
        }
        z = startZ();
        x++;
        if (x <= endX()) {
            return;
        }
        chunkZ++;
        if (chunkZ > lastChunkZ) {
            chunkZ = firstChunkZ;
            chunkX++;
            if (chunkX > lastChunkX) {
                finished = true;
                return;
            }
        }
        x = startX();
        z = startZ();
    }

    /** How many blocks there are in total, which is what a progress line is measured against. */
    public long total() {
        return bounds.area() * (highestY - lowestY + 1L);
    }

    /** How many have been visited. */
    public long done() {
        return done;
    }

    private int startX() {
        return BlockWalk.firstIn(chunkX, bounds.minX());
    }

    private int endX() {
        return BlockWalk.lastIn(chunkX, bounds.maxX());
    }

    private int startZ() {
        return BlockWalk.firstIn(chunkZ, bounds.minZ());
    }

    private int endZ() {
        return BlockWalk.lastIn(chunkZ, bounds.maxZ());
    }
}
