package com.uxplima.plots.domain.work;

import java.util.Objects;

import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

/**
 * The order every block operation visits a plot in, written once.
 *
 * <p>Two things need it and they need it to be the same thing. {@link BlockCursor} walks the order to carry
 * work out, and a snapshot decodes its runs by counting along it. When the two disagree, every restored
 * block comes back in the wrong place: not an error, not a crash, a plot rebuilt inside out. That happened
 * the day the walk changed, and the round trip test is what caught it, which is the good outcome of a bad
 * shape. The shape was two copies of one rule.
 *
 * <p>The order is chunk by chunk, and inside a chunk it is up the column, then along z, then along x.
 * Chunks go along z first and then along x, which is arbitrary and only has to be decided once.
 *
 * <p>A chunk at the edge of a plot is cut, and the cut parts are what this counts. A plot of sixty four
 * starting at x of eight covers five chunks across, and the first and last of them hold eight columns
 * rather than sixteen.
 */
@NullMarked
public final class BlockWalk {

    /** How wide a chunk is, which is the one number about the server this domain knows. */
    public static final int CHUNK = 16;

    private BlockWalk() {}

    /** The chunk a block coordinate falls in, which is a division that rounds the right way below zero. */
    public static int chunkOf(int block) {
        return Math.floorDiv(block, CHUNK);
    }

    /** The first block of a chunk that is inside the plot, which is not the chunk's own corner. */
    public static int firstIn(int chunk, int lowest) {
        return Math.max(lowest, chunk * CHUNK);
    }

    /** The last block of a chunk that is inside the plot. */
    public static int lastIn(int chunk, int highest) {
        return Math.min(highest, chunk * CHUNK + CHUNK - 1);
    }

    /** One chunk's part of a plot: which chunk, and how many of the plot's blocks it holds. */
    public record ChunkPart(int chunkX, int chunkZ, long blocks) {}

    /**
     * Every chunk a plot touches, in the order the walk visits them, each with how many blocks of the plot it holds.
     *
     * <p>What a snapshot file is cut into: a section per chunk, so a chunk can be told apart, checked and put back on
     * its own, and a damaged one is named rather than taking the whole picture with it.
     */
    public static java.util.List<ChunkPart> chunks(PlotBounds bounds, int lowestY, int highestY) {
        Objects.requireNonNull(bounds, "bounds");
        long height = highestY - lowestY + 1L;
        java.util.List<ChunkPart> parts = new java.util.ArrayList<>();
        for (int chunkX = chunkOf(bounds.minX()); chunkX <= chunkOf(bounds.maxX()); chunkX++) {
            long width = lastIn(chunkX, bounds.maxX()) - firstIn(chunkX, bounds.minX()) + 1L;
            for (int chunkZ = chunkOf(bounds.minZ()); chunkZ <= chunkOf(bounds.maxZ()); chunkZ++) {
                long depth = lastIn(chunkZ, bounds.maxZ()) - firstIn(chunkZ, bounds.minZ()) + 1L;
                parts.add(new ChunkPart(chunkX, chunkZ, width * depth * height));
            }
        }
        return java.util.List.copyOf(parts);
    }

    /**
     * Where a position sits in the walk, counted from the first block.
     *
     * <p>Whole chunk columns first, then whole chunks within the one column, then the block inside the
     * chunk. Every term is a count of blocks rather than of chunks, because a chunk at the edge of a plot
     * holds fewer than a chunk in the middle and counting chunks would be right only for a plot that
     * happened to start on a chunk line.
     */
    public static long indexOf(PlotBounds bounds, int lowestY, int highestY, int blockX, int y, int blockZ) {
        Objects.requireNonNull(bounds, "bounds");
        long height = highestY - lowestY + 1L;
        int chunkX = chunkOf(blockX);
        int chunkZ = chunkOf(blockZ);
        int firstX = firstIn(chunkX, bounds.minX());
        int firstZ = firstIn(chunkZ, bounds.minZ());
        long wholeColumnsOfChunks = (long) (firstX - bounds.minX()) * bounds.depth() * height;
        long chunksBefore = (long) (lastIn(chunkX, bounds.maxX()) - firstX + 1) * (firstZ - bounds.minZ()) * height;
        long inside =
                ((long) (blockX - firstX) * (lastIn(chunkZ, bounds.maxZ()) - firstZ + 1) + (blockZ - firstZ)) * height
                        + (y - lowestY);
        return wholeColumnsOfChunks + chunksBefore + inside;
    }
}
