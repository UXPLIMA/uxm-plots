package com.uxplima.plots.domain.work;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.world.PlotTerrain;
import org.jspecify.annotations.NullMarked;

/**
 * Put the road and the walls back between two plots that are separate again.
 *
 * <p>The generator's own answer over the pair, which paints the road, both walls and the plot ground either
 * side of them. Asked of {@link PlotTerrain} rather than decided, for the same reason a reset is: a road
 * painted separately would drift from the one the generator wrote and leave a seam you can see.
 *
 * <p>It stops at the top of the wall. Everything above the ground is left exactly as it is, so somebody who
 * merged two plots, built a house across the seam and then unmerged gets a house with a road through it.
 * That is what unmerging means and it is theirs to sort out; a plan that cleared the house instead would be
 * a command that destroys a build to undo a setting.
 */
@NullMarked
public record SeamPlan(PlotTerrain terrain, PlotBounds strip, boolean claimed) implements BlockPlan {

    public SeamPlan {
        Objects.requireNonNull(terrain, "terrain");
        Objects.requireNonNull(strip, "strip");
    }

    @Override
    public int lowestY() {
        return terrain.spec().layers().bottomY();
    }

    @Override
    public int highestY() {
        return terrain.wallTopY();
    }

    @Override
    public Optional<String> materialAt(int blockX, int y, int blockZ) {
        if (!strip.contains(blockX, blockZ)) {
            return Optional.empty();
        }
        return terrain.materialAt(blockX, y, blockZ, claimed);
    }
}
