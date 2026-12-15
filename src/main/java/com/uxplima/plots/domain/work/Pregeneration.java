package com.uxplima.plots.domain.work;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record Pregeneration(int centreX, int centreZ, int radiusChunks) {

    public Pregeneration {
        if (radiusChunks < 0) {
            throw new IllegalArgumentException("a square cannot reach " + radiusChunks + " chunks out");
        }
    }

    @NullMarked
    public record ChunkAt(int x, int z) {}

    public long total() {
        long side = 2L * radiusChunks + 1L;
        return side * side;
    }

    public boolean finished(long done) {
        return done >= total();
    }

    public ChunkAt at(long index) {
        if (index < 0 || index >= total()) {
            throw new IllegalArgumentException("step " + index + " is outside a square of " + total() + " chunks");
        }
        long ring = ringOf(index);
        if (ring == 0L) {
            return new ChunkAt(centreX, centreZ);
        }
        long before = (2L * ring - 1L) * (2L * ring - 1L);
        long offset = index - before;
        long side = 2L * ring;
        if (offset < side) {
            return chunk(ring, -ring + offset);
        }
        if (offset < 2L * side) {
            return chunk(ring - (offset - side), ring);
        }
        if (offset < 3L * side) {
            return chunk(-ring, ring - (offset - 2L * side));
        }
        return chunk(-ring + (offset - 3L * side), -ring);
    }

    private static long ringOf(long index) {
        long guess = (long) Math.ceil((Math.sqrt(index + 1.0d) - 1.0d) / 2.0d);
        while (guess > 0L && (2L * (guess - 1L) + 1L) * (2L * (guess - 1L) + 1L) > index) {
            guess--;
        }
        while ((2L * guess + 1L) * (2L * guess + 1L) <= index) {
            guess++;
        }
        return guess;
    }

    private ChunkAt chunk(long x, long z) {
        return new ChunkAt(Math.toIntExact(centreX + x), Math.toIntExact(centreZ + z));
    }
}
