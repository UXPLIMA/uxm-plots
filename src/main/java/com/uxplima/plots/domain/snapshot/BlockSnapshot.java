package com.uxplima.plots.domain.snapshot;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.work.BlockPlan;
import org.jspecify.annotations.NullMarked;

/**
 * What a plot looked like, small enough to keep.
 *
 * <p>A plot of sixty four blocks is about half a million of them, and one row per block would be half a
 * million rows for a plot that is mostly air and mostly dirt. So it is kept as runs: a material and how
 * many of it there were, in the order the cursor walks. A plot nobody has built on is a handful of runs; a
 * plot somebody has filled is still far smaller than the blocks it holds.
 *
 * <p>It is a {@link BlockPlan}, so restoring one is the same machinery as resetting a plot. The position it
 * is asked about is turned back into a place in the walk, and the run holding that place is found by
 * halving a list of starts that is worked out once when the snapshot is built. Working it out per block
 * instead would turn a restore from one pass into one pass per run.
 *
 * <p>The order it was written in is the order {@code BlockCursor} walks: up the column, then along z, then
 * along x. The two have to agree, and the test that holds them together is a round trip.
 *
 * <p>It is a class rather than a record because of that list of starts: it is derived from the runs, it is
 * needed on every lookup, and a record cannot hold it.
 */
@NullMarked
public final class BlockSnapshot implements BlockPlan {

    private final PlotBounds bounds;
    private final int lowestY;
    private final int highestY;
    private final List<String> palette;
    private final int[] runMaterials;
    private final int[] runLengths;

    /** Where each run starts in the walk, worked out once. */
    private final long[] runStarts;

    public BlockSnapshot(
            PlotBounds bounds, int lowestY, int highestY, List<String> palette, int[] runMaterials, int[] runLengths) {
        this.bounds = Objects.requireNonNull(bounds, "bounds");
        Objects.requireNonNull(palette, "palette");
        Objects.requireNonNull(runMaterials, "runMaterials");
        Objects.requireNonNull(runLengths, "runLengths");
        if (highestY < lowestY) {
            throw new IllegalArgumentException("the highest block " + highestY + " is below the lowest " + lowestY);
        }
        if (runMaterials.length != runLengths.length) {
            throw new IllegalArgumentException("there are " + runMaterials.length + " runs and " + runLengths.length
                    + " lengths, which cannot both be right");
        }
        this.lowestY = lowestY;
        this.highestY = highestY;
        this.palette = List.copyOf(palette);
        this.runMaterials = runMaterials.clone();
        this.runLengths = runLengths.clone();
        this.runStarts = new long[runLengths.length];

        long at = 0;
        for (int index = 0; index < this.runLengths.length; index++) {
            if (this.runLengths[index] < 1) {
                throw new IllegalArgumentException("a run of " + this.runLengths[index] + " blocks is not a run");
            }
            if (this.runMaterials[index] < 0 || this.runMaterials[index] >= this.palette.size()) {
                throw new IllegalArgumentException("a run names material " + this.runMaterials[index]
                        + ", and the palette holds " + this.palette.size());
            }
            runStarts[index] = at;
            at += this.runLengths[index];
        }
        long expected = bounds.area() * (highestY - lowestY + 1L);
        if (at != expected) {
            throw new IllegalArgumentException("the runs cover " + at + " blocks and the plot holds " + expected);
        }
    }

    public PlotBounds bounds() {
        return bounds;
    }

    public List<String> palette() {
        return palette;
    }

    /** The material of each run, by its place in the palette. A copy, because arrays are not immutable. */
    public int[] runMaterials() {
        return runMaterials.clone();
    }

    /** How long each run is. A copy, for the same reason. */
    public int[] runLengths() {
        return runLengths.clone();
    }

    @Override
    public int lowestY() {
        return lowestY;
    }

    @Override
    public int highestY() {
        return highestY;
    }

    @Override
    public Optional<String> materialAt(int blockX, int y, int blockZ) {
        if (!bounds.contains(blockX, blockZ) || y < lowestY || y > highestY) {
            return Optional.empty();
        }
        return Optional.of(palette.get(runMaterials[runHolding(indexOf(blockX, y, blockZ))]));
    }

    /** How many runs this snapshot holds, which is what a size line reads. */
    public int runs() {
        return runLengths.length;
    }

    /** How many blocks it covers. */
    public long blocks() {
        return bounds.area() * (highestY - lowestY + 1L);
    }

    /**
     * Where a position sits in the walk.
     *
     * <p>The order is the cursor's: up the column, then along z, then along x. Changing one without the
     * other would read every restored block from the wrong place, and the round trip test is what holds
     * them together.
     */
    private long indexOf(int blockX, int y, int blockZ) {
        long height = highestY - lowestY + 1L;
        long column = (long) (blockX - bounds.minX()) * bounds.depth() + (blockZ - bounds.minZ());
        return column * height + (y - lowestY);
    }

    /** Which run holds a place in the walk, found by halving the starts. */
    private int runHolding(long index) {
        int low = 0;
        int high = runLengths.length - 1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            long start = runStarts[middle];
            if (index < start) {
                high = middle - 1;
            } else if (index >= start + runLengths[middle]) {
                low = middle + 1;
            } else {
                return middle;
            }
        }
        throw new IllegalStateException("block " + index + " is in no run, and the runs were checked to cover all");
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof BlockSnapshot snapshot
                && bounds.equals(snapshot.bounds)
                && lowestY == snapshot.lowestY
                && highestY == snapshot.highestY
                && palette.equals(snapshot.palette)
                && Arrays.equals(runMaterials, snapshot.runMaterials)
                && Arrays.equals(runLengths, snapshot.runLengths);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                bounds, lowestY, highestY, palette, Arrays.hashCode(runMaterials), Arrays.hashCode(runLengths));
    }

    @Override
    public String toString() {
        return "BlockSnapshot[" + bounds + ", y " + lowestY + " to " + highestY + ", " + runs() + " runs]";
    }
}
