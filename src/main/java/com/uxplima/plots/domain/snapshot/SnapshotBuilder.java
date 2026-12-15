package com.uxplima.plots.domain.snapshot;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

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

    public void newChunk() {
        closeRun();
        currentMaterial = -1;
    }

    public long accepted() {
        return accepted;
    }

    public long expected() {
        return bounds.area() * (highestY - lowestY + 1L);
    }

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
