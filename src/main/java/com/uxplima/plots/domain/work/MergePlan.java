package com.uxplima.plots.domain.work;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotGrid;
import com.uxplima.plots.domain.world.PlotTerrain;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record MergePlan(PlotTerrain terrain, PlotBounds strip, int clearAbove, List<PlotBounds> build)
        implements BlockPlan {

    public MergePlan {
        Objects.requireNonNull(terrain, "terrain");
        Objects.requireNonNull(strip, "strip");
        build = List.copyOf(Objects.requireNonNull(build, "build"));
    }

    @Override
    public int lowestY() {
        return terrain.lowestY();
    }

    @Override
    public int highestY() {
        return clearAbove;
    }

    @Override
    public Optional<String> materialAt(int blockX, int y, int blockZ) {
        if (!strip.contains(blockX, blockZ)) {
            return Optional.empty();
        }
        if (PlotGrid.onTheOuterWall(build, blockX, blockZ)) {
            return Optional.of(terrain.ringAt(y, true).orElse("AIR"));
        }
        return Optional.of(terrain.insideAt(y).orElse("AIR"));
    }
}
