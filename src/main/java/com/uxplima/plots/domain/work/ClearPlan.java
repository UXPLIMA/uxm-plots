package com.uxplima.plots.domain.work;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.world.PlotTerrain;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record ClearPlan(PlotTerrain terrain, PlotBounds bounds, int ceiling) implements BlockPlan {

    public ClearPlan {
        Objects.requireNonNull(terrain, "terrain");
        Objects.requireNonNull(bounds, "bounds");
    }

    @Override
    public int lowestY() {
        return terrain.lowestY();
    }

    @Override
    public int highestY() {
        return ceiling;
    }

    @Override
    public Optional<String> materialAt(int blockX, int y, int blockZ) {
        if (bounds.isEdge(blockX, blockZ) || !bounds.contains(blockX, blockZ)) {
            return Optional.empty();
        }
        int ground = terrain.spec().layers().topY();
        if (y == ground) {
            return Optional.empty();
        }
        if (y > ground) {
            return Optional.of(terrain.materialAt(blockX, y, blockZ, false).orElse("AIR"));
        }
        return terrain.materialAt(blockX, y, blockZ, false);
    }
}
