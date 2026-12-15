package com.uxplima.plots.domain.work;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.world.PlotTerrain;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record SeamPlan(PlotTerrain terrain, PlotBounds strip, java.util.function.Predicate<PlotCoordinates> claimed)
        implements BlockPlan {

    public SeamPlan(PlotTerrain terrain, PlotBounds strip, boolean claimed) {
        this(terrain, strip, square -> claimed);
    }

    public SeamPlan {
        Objects.requireNonNull(terrain, "terrain");
        Objects.requireNonNull(strip, "strip");
        Objects.requireNonNull(claimed, "claimed");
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
        if (!strip.contains(blockX, blockZ)) {
            return Optional.empty();
        }
        boolean taken =
                terrain.spec().grid().plotAt(blockX, blockZ).map(claimed::test).orElse(false);
        Optional<String> material = terrain.materialAt(blockX, y, blockZ, taken);
        if (material.isEmpty() && y < terrain.floorY()) {
            return Optional.of("AIR");
        }
        if (material.isEmpty() && y == terrain.wallTopY() && atTheEnds(blockX, blockZ)) {
            return Optional.of("AIR");
        }
        return material;
    }

    private boolean atTheEnds(int blockX, int blockZ) {
        boolean end =
                blockX == strip.minX() || blockX == strip.maxX() || blockZ == strip.minZ() || blockZ == strip.maxZ();
        return end && terrain.spec().grid().isRoad(blockX, blockZ);
    }
}
