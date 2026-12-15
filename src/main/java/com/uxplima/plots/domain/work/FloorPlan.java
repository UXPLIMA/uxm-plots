package com.uxplima.plots.domain.work;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.BuildShape;
import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record FloorPlan(PlotBounds bounds, int y, List<String> pattern, int tile, BuildShape shape)
        implements BlockPlan {

    public FloorPlan(PlotBounds bounds, int y, List<String> pattern, int tile) {
        this(bounds, y, pattern, tile, BuildShape.of(bounds));
    }

    public FloorPlan {
        Objects.requireNonNull(bounds, "bounds");
        Objects.requireNonNull(shape, "shape");
        Objects.requireNonNull(pattern, "pattern");
        if (pattern.isEmpty()) {
            throw new IllegalArgumentException("a floor pattern names no material");
        }
        if (tile < 1) {
            throw new IllegalArgumentException("a pattern square is at least one block wide, got " + tile);
        }
        pattern = List.copyOf(pattern);
    }

    @Override
    public int lowestY() {
        return y;
    }

    @Override
    public int highestY() {
        return y;
    }

    @Override
    public Optional<String> materialAt(int blockX, int blockY, int blockZ) {
        if (blockY != y || !bounds.contains(blockX, blockZ) || shape.isEdge(blockX, blockZ)) {
            return Optional.empty();
        }
        return Optional.of(pattern.get(indexAt(blockX, blockZ)));
    }

    private int indexAt(int blockX, int blockZ) {
        int column = Math.floorDiv(blockX - shape.minX(), tile);
        int row = Math.floorDiv(blockZ - shape.minZ(), tile);
        return Math.floorMod(column + row, pattern.size());
    }
}
