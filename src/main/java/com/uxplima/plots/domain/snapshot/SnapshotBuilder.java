package com.uxplima.plots.domain.snapshot;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

/**
 * Builds a snapshot from the blocks as they are read, one at a time.
 *
 * <p>It is fed in the order the cursor walks and it never looks back, so taking a snapshot costs one pass
 * over the plot and holds a palette and two growing lists rather than the blocks themselves. A plot that is
 * mostly air and mostly dirt ends as a few hundred runs.
 *
 * <p>It refuses to hand back a snapshot that does not cover the whole plot. A half read snapshot restored
 * later would fill the rest with whatever the last run happened to be, which is worse than not having one.
 */
@NullMarked
public final class SnapshotBuilder {

    private final PlotBounds bounds;
    private final int lowestY;
    private final int highestY;

    private final Map<String, Integer> paletteIndex = new LinkedHashMap<>();
    private final List<Integer> runMaterials = new ArrayList<>();
    private final List<Integer> runLengths = new ArrayList<>();

    private int currentMaterial = -1;
    private int currentLength;
    private long accepted;

    public SnapshotBuilder(PlotBounds bounds, int lowestY, int highestY) {
        this.bounds = Objects.requireNonNull(bounds, "bounds");
        if (highestY < lowestY) {
            throw new IllegalArgumentException("the highest block " + highestY + " is below the lowest " + lowestY);
        }
        this.lowestY = lowestY;
        this.highestY = highestY;
    }

    /** Take the next block. */
    public void accept(String material) {
        Objects.requireNonNull(material, "material");
        int index = paletteIndex.computeIfAbsent(material, key -> paletteIndex.size());
        if (index == currentMaterial) {
            currentLength++;
        } else {
            closeRun();
            currentMaterial = index;
            currentLength = 1;
        }
        accepted++;
    }

    /**
     * The blocks that follow are in a different chunk from the ones before.
     *
     * <p>A run stops here whether or not the material changes. Requirement twenty five asks for it and the
     * reason is that a run reaching across a chunk line is a run that cannot be read without the chunk
     * next to it: a picture of one chunk, or a restore of one, needs the file to be cut where the world is.
     *
     * <p>It costs one extra run per chunk on a plot of one material, which is nothing against what it buys.
     */
    public void newChunk() {
        closeRun();
        currentMaterial = -1;
    }

    /** How many blocks have been taken so far. */
    public long accepted() {
        return accepted;
    }

    /** How many there are to take in total. */
    public long expected() {
        return bounds.area() * (highestY - lowestY + 1L);
    }

    /**
     * The snapshot.
     *
     * @throws IllegalStateException when the whole plot has not been read
     */
    public BlockSnapshot build() {
        if (accepted != expected()) {
            throw new IllegalStateException(
                    "the snapshot has " + accepted + " blocks and the plot holds " + expected());
        }
        closeRun();
        int[] materials = new int[runMaterials.size()];
        int[] lengths = new int[runLengths.size()];
        for (int index = 0; index < materials.length; index++) {
            materials[index] = runMaterials.get(index);
            lengths[index] = runLengths.get(index);
        }
        return new BlockSnapshot(bounds, lowestY, highestY, List.copyOf(paletteIndex.keySet()), materials, lengths);
    }

    private void closeRun() {
        if (currentLength > 0) {
            runMaterials.add(currentMaterial);
            runLengths.add(currentLength);
            currentLength = 0;
        }
    }
}
