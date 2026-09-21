package com.uxplima.plots.adapter.outbound.work;

import org.bukkit.World;

import org.jspecify.annotations.NullMarked;

/**
 * What the queue does at one block.
 *
 * <p>Two things do: applying a plan, which writes, and taking a snapshot, which reads. Both walk the same
 * plot in the same order a batch at a time on the region that owns each block, and neither of them needs to
 * know how that happens. Without this the queue would either be written twice or grow a flag saying which
 * of two jobs it is.
 */
@NullMarked
public interface BlockTask {

    /** The lowest block this task has anything to do with. */
    int lowestY();

    /** The highest block this task has anything to do with. */
    int highestY();

    /**
     * Deal with one block.
     *
     * <p>Called on the region that owns it, so it may read and write the world freely.
     *
     * @return whether anything changed, which is what a finished line counts
     */
    boolean visit(World world, int blockX, int y, int blockZ);
}
