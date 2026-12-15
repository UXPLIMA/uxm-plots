package com.uxplima.plots.domain.work;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.world.PlotTerrain;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record MarkerPlan(PlotTerrain terrain, PlotBounds bounds, boolean claimed) implements BlockPlan {

    public MarkerPlan {
        Objects.requireNonNull(terrain, "terrain");
        Objects.requireNonNull(bounds, "bounds");
    }

    @Override
    public int lowestY() {
        return terrain.lowestY();
    }

    @Override
    public int highestY() {
        return terrain.highestY();
    }

    @Override
    public Optional<String> materialAt(int blockX, int y, int blockZ) {
        if (!bounds.isEdge(blockX, blockZ) || !terrain.isClaimMarker(blockX, y, blockZ)) {
            return Optional.empty();
        }
        return terrain.materialAt(blockX, y, blockZ, claimed);
    }
}
