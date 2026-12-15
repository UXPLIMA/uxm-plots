package com.uxplima.plots.domain;

import org.jspecify.annotations.NullMarked;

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

    public int width() {
        return maxX - minX + 1;
    }

    public int depth() {
        return maxZ - minZ + 1;
    }

    public long area() {
        return (long) width() * depth();
    }

    public boolean contains(int blockX, int blockZ) {
        return blockX >= minX && blockX <= maxX && blockZ >= minZ && blockZ <= maxZ;
    }

    public boolean isEdge(int blockX, int blockZ) {
        return contains(blockX, blockZ) && (blockX == minX || blockX == maxX || blockZ == minZ || blockZ == maxZ);
    }

    public PlotBounds grownBy(int blocks) {
        if (blocks < 0) {
            throw new IllegalArgumentException("cannot grow bounds by " + blocks);
        }
        return new PlotBounds(minX - blocks, minZ - blocks, maxX + blocks, maxZ + blocks);
    }

    public PlotBounds union(PlotBounds other) {
        return new PlotBounds(
                Math.min(minX, other.minX),
                Math.min(minZ, other.minZ),
                Math.max(maxX, other.maxX),
                Math.max(maxZ, other.maxZ));
    }
}
