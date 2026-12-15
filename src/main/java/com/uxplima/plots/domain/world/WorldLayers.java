package com.uxplima.plots.domain.world;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record WorldLayers(int bottomY, List<WorldLayer> bands) {

    public WorldLayers {
        Objects.requireNonNull(bands, "bands");
        if (bands.isEmpty()) {
            throw new IllegalArgumentException("a plot world is made of at least one layer");
        }
        bands = List.copyOf(bands);
        long height = 0;
        for (WorldLayer band : bands) {
            height += band.thickness();
        }
        if (bottomY + height - 1 > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("the layers add up to a world taller than the world can be");
        }
    }

    public int height() {
        int height = 0;
        for (WorldLayer band : bands) {
            height += band.thickness();
        }
        return height;
    }

    public int walkableY() {
        return topY() + 1;
    }

    public int topY() {
        return bottomY + height() - 1;
    }

    public Optional<String> materialAt(int y) {
        if (y < bottomY || y > topY()) {
            return Optional.empty();
        }
        int remaining = y - bottomY;
        for (WorldLayer band : bands) {
            if (remaining < band.thickness()) {
                return Optional.of(band.material());
            }
            remaining -= band.thickness();
        }
        throw new IllegalStateException("the layers do not cover y " + y + ", which the bounds check allowed");
    }

    public String surfaceMaterial() {
        return bands.get(bands.size() - 1).material();
    }
}
