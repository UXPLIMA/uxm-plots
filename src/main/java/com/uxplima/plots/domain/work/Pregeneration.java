package com.uxplima.plots.domain.work;

import org.jspecify.annotations.NullMarked;

/**
 * Which chunk a world generates next, and how many there are in all.
 *
 * <p>A square of chunks around the world's origin, walked as a spiral from the middle out. Outwards rather
 * than row by row, because a world generated in rows is a world where the far corner is finished and the
 * ground under the second plot is not: players start at the middle and the middle is what has to be there.
 *
 * <p><b>Nothing is stored but how far it has got.</b> The chunk at any point in the walk is worked out from
 * one number, so a restart picks up where it stopped without a list of what has been done, and a radius the
 * operator widens does not invalidate anything: the first chunks of the bigger square are the same chunks
 * in the same order.
 *
 * <p>Pure arithmetic. It knows nothing about a server, a chunk, or how long generating one takes.
 *
 * @param centreX the chunk the walk starts on
 * @param centreZ the same
 * @param radiusChunks how far out the square reaches, in chunks, where zero is the centre chunk alone
 */
@NullMarked
public record Pregeneration(int centreX, int centreZ, int radiusChunks) {

    public Pregeneration {
        if (radiusChunks < 0) {
            throw new IllegalArgumentException("a square cannot reach " + radiusChunks + " chunks out");
        }
    }

    /** One chunk of a world, by its chunk coordinates. */
    @NullMarked
    public record ChunkAt(int x, int z) {}

    /** How many chunks the whole square holds. */
    public long total() {
        long side = 2L * radiusChunks + 1L;
        return side * side;
    }

    /** Whether the walk has reached the edge of the square. */
    public boolean finished(long done) {
        return done >= total();
    }

    /**
     * The chunk at step {@code index} of the walk.
     *
     * <p>Step zero is the centre. Every step after it is on the ring the arithmetic below picks out, so no
     * step is ever visited twice and none is skipped.
     *
     * @throws IllegalArgumentException when the step is outside the square, which is a caller that did not
     *     ask {@link #finished} first
     */
    public ChunkAt at(long index) {
        if (index < 0 || index >= total()) {
            throw new IllegalArgumentException("step " + index + " is outside a square of " + total() + " chunks");
        }
        long ring = ringOf(index);
        if (ring == 0L) {
            return new ChunkAt(centreX, centreZ);
        }
        // The rings before this one fill a square of side 2r-1, so the first step of this ring is right
        // after that square's last.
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

    /**
     * Which ring {@code index} falls on.
     *
     * <p>Ring {@code r} ends at step {@code (2r+1)^2 - 1}, so the ring is the smallest {@code r} whose
     * square is bigger than the step. The square root gets close and the two corrections make it exact:
     * a double is not to be trusted with the boundary of a square, and the boundary is where every step of
     * this walk lands.
     */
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
