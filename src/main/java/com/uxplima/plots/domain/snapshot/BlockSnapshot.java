package com.uxplima.plots.domain.snapshot;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.work.BlockPlan;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class BlockSnapshot implements BlockPlan {

    private final PlotBounds bounds;
    private final int lowestY;
    private final int highestY;
    private final List<String> palette;
    private final int[] runMaterials;
    private final int[] runLengths;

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

    public int[] runMaterials() {
        return runMaterials.clone();
    }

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

    public int runs() {
        return runLengths.length;
    }

    public long blocks() {
        return bounds.area() * (highestY - lowestY + 1L);
    }

    private long indexOf(int blockX, int y, int blockZ) {
        return com.uxplima.plots.domain.work.BlockWalk.indexOf(bounds, lowestY, highestY, blockX, y, blockZ);
    }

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
