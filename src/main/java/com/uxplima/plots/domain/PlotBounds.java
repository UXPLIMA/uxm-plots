package com.uxplima.plots.domain;

import org.jspecify.annotations.NullMarked;

/**
 * The square of blocks one plot covers, both corners included.
 *
 * <p>It carries no height. A plot owns its whole column from the bottom of the world to the top, because a
 * player who may build on a plot may build anywhere above and below it, and a rule that stopped at a height
 * would be a rule an operator has to explain.
 *
 * @param minX the west edge, included
 * @param minZ the north edge, included
 * @param maxX the east edge, included
 * @param maxZ the south edge, included
 */
@NullMarked
public record PlotBounds(int minX, int minZ, int maxX, int maxZ) {

    public PlotBounds {
        if (maxX < minX) {
            throw new IllegalArgumentException("maxX " + maxX + " is west of minX " + minX);
        }
        if (maxZ < minZ) {
            throw new IllegalArgumentException("maxZ " + maxZ + " is north of minZ " + minZ);
        }
    }

    /** How many blocks wide, along the x axis. */
    public int width() {
        return maxX - minX + 1;
    }

    /** How many blocks deep, along the z axis. */
    public int depth() {
        return maxZ - minZ + 1;
    }

    /** How many blocks one layer of this plot holds. A long, because a large plot overflows an int. */
    public long area() {
        return (long) width() * depth();
    }

    /** Whether the block column at ({@code blockX}, {@code blockZ}) stands inside these bounds. */
    public boolean contains(int blockX, int blockZ) {
        return blockX >= minX && blockX <= maxX && blockZ >= minZ && blockZ <= maxZ;
    }

    /** Whether the block column stands on the outermost ring of these bounds, which is the plot's edge. */
    public boolean isEdge(int blockX, int blockZ) {
        return contains(blockX, blockZ) && (blockX == minX || blockX == maxX || blockZ == minZ || blockZ == maxZ);
    }

    /**
     * These bounds grown by {@code blocks} on every side.
     *
     * <p>The cross boundary protections need this: a piston at the edge of a neighbour reaches into this
     * plot, so the question they ask is whether a block just outside the wall is about to move a block just
     * inside it.
     */
    public PlotBounds grownBy(int blocks) {
        if (blocks < 0) {
            throw new IllegalArgumentException("cannot grow bounds by " + blocks);
        }
        return new PlotBounds(minX - blocks, minZ - blocks, maxX + blocks, maxZ + blocks);
    }

    /** The bounds that cover both of these and everything between them. */
    public PlotBounds union(PlotBounds other) {
        return new PlotBounds(
                Math.min(minX, other.minX),
                Math.min(minZ, other.minZ),
                Math.max(maxX, other.maxX),
                Math.max(maxZ, other.maxZ));
    }
}
