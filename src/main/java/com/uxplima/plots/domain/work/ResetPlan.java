package com.uxplima.plots.domain.work;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.world.PlotTerrain;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record ResetPlan(PlotTerrain terrain, boolean claimed, int floor, int ceiling) implements BlockPlan {

    public ResetPlan {
        Objects.requireNonNull(terrain, "terrain");
    }

    @Override
    public int lowestY() {
        return Math.min(floor, terrain.lowestY());
    }

    @Override
    public int highestY() {
        return ceiling;
    }

    @Override
    public Optional<String> materialAt(int blockX, int y, int blockZ) {
        return Optional.of(terrain.materialAt(blockX, y, blockZ, claimed).orElse("AIR"));
    }
}
