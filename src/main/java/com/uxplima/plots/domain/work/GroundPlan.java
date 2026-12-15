package com.uxplima.plots.domain.work;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.BuildShape;
import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record GroundPlan(PlotBounds bounds, int bottomY, int groundY, List<String> pattern, int tile, BuildShape shape)
        implements BlockPlan {

    public GroundPlan(PlotBounds bounds, int bottomY, int groundY, List<String> pattern, int tile) {
        this(bounds, bottomY, groundY, pattern, tile, BuildShape.of(bounds));
    }

    public GroundPlan {
        Objects.requireNonNull(bounds, "bounds");
        Objects.requireNonNull(shape, "shape");
        Objects.requireNonNull(pattern, "pattern");
        if (pattern.isEmpty()) {
            throw new IllegalArgumentException("a ground pattern names no material");
        }
        if (tile < 1) {
            throw new IllegalArgumentException("a pattern square is at least one block wide, got " + tile);
        }
        if (groundY <= bottomY) {
            throw new IllegalArgumentException("a world whose floor is its bottom has no ground to set");
        }
        pattern = List.copyOf(pattern);
    }

    @Override
    public int lowestY() {
        return bottomY + 1;
    }

    @Override
    public int highestY() {
        return groundY - 1;
    }

    @Override
    public Optional<String> materialAt(int blockX, int y, int blockZ) {
        if (y <= bottomY || y >= groundY) {
            return Optional.empty();
        }
        if (!bounds.contains(blockX, blockZ) || shape.isEdge(blockX, blockZ)) {
            return Optional.empty();
        }
        int column = Math.floorDiv(blockX - shape.minX(), tile);
        int row = Math.floorDiv(blockZ - shape.minZ(), tile);
        return Optional.of(pattern.get(Math.floorMod(column + row, pattern.size())));
    }
}
