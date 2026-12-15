package com.uxplima.plots.domain.work;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.BuildShape;
import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record WallPlan(PlotBounds bounds, int groundY, List<String> body, List<String> top, int tile, BuildShape shape)
        implements BlockPlan {

    public WallPlan(PlotBounds bounds, int groundY, List<String> body, List<String> top, int tile) {
        this(bounds, groundY, body, top, tile, BuildShape.of(bounds));
    }

    public WallPlan {
        Objects.requireNonNull(bounds, "bounds");
        Objects.requireNonNull(shape, "shape");
        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(top, "top");
        if (body.isEmpty() && top.isEmpty()) {
            throw new IllegalArgumentException("a wall plan changes nothing at all");
        }
        if (tile < 1) {
            throw new IllegalArgumentException("a pattern run is at least one block long, got " + tile);
        }
        body = List.copyOf(body);
        top = List.copyOf(top);
    }

    public static WallPlan justTheTop(PlotBounds bounds, int groundY, String top) {
        return new WallPlan(bounds, groundY, List.of(), List.of(top), 1);
    }

    @Override
    public int lowestY() {
        return groundY;
    }

    @Override
    public int highestY() {
        return groundY + 1;
    }

    @Override
    public Optional<String> materialAt(int blockX, int y, int blockZ) {
        if (!bounds.contains(blockX, blockZ) || !shape.isEdge(blockX, blockZ)) {
            return Optional.empty();
        }
        if (y == groundY) {
            return pick(body, blockX, blockZ);
        }
        return y == groundY + 1 ? pick(top, blockX, blockZ) : Optional.empty();
    }

    private Optional<String> pick(List<String> pattern, int blockX, int blockZ) {
        if (pattern.isEmpty()) {
            return Optional.empty();
        }
        int column = Math.floorDiv(blockX - shape.minX(), tile);
        int row = Math.floorDiv(blockZ - shape.minZ(), tile);
        return Optional.of(pattern.get(Math.floorMod(column + row, pattern.size())));
    }
}
