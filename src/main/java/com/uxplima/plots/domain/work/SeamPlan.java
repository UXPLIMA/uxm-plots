package com.uxplima.plots.domain.work;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotCoordinates;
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
public record SeamPlan(PlotTerrain terrain, PlotBounds strip, java.util.function.Predicate<PlotCoordinates> claimed)
        implements BlockPlan {

    /** The same answer for both walls, which an owner parting their own plots gives: both are still theirs. */
    public SeamPlan(PlotTerrain terrain, PlotBounds strip, boolean claimed) {
        this(terrain, strip, square -> claimed);
    }

    /**
     * Each wall painted as its own plot stands.
     *
     * <p>A group broken up because a plot changed hands puts the road back between plots that may now be
     * nobody's. Painted claimed on both sides, a released plot's wall said it was taken on the side facing
     * the rest of the old build, and the colour is how a player walking the road finds a free plot.
     */
    public SeamPlan {
        Objects.requireNonNull(terrain, "terrain");
        Objects.requireNonNull(strip, "strip");
        Objects.requireNonNull(claimed, "claimed");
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
        boolean taken =
                terrain.spec().grid().plotAt(blockX, blockZ).map(claimed::test).orElse(false);
        return terrain.materialAt(blockX, y, blockZ, taken);
    }
}
