package com.uxplima.plots.domain.work;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.world.PlotTerrain;
import org.jspecify.annotations.NullMarked;

/**
 * The claim markers on one plot's edge, painted for whether the plot is taken, and nothing else.
 *
 * <p>The plan a claim runs in a world with a design. A plain world has one marker, the block on top of the
 * ring, and {@link WallPlan#justTheTop} paints it. A design can put its markers at any height of the edge,
 * or leave the edge with none, so this asks the terrain which blocks are markers rather than assuming.
 */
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
