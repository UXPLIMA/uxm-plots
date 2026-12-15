package com.uxplima.plots.domain.work;

import java.util.Objects;

import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class BlockWalk {

    public static final int CHUNK = 16;

    private BlockWalk() {}

    public static int chunkOf(int block) {
        return Math.floorDiv(block, CHUNK);
    }

    public static int firstIn(int chunk, int lowest) {
        return Math.max(lowest, chunk * CHUNK);
    }

    public static int lastIn(int chunk, int highest) {
        return Math.min(highest, chunk * CHUNK + CHUNK - 1);
    }

    public record ChunkPart(int chunkX, int chunkZ, long blocks) {}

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
