package com.uxplima.plots.domain.work;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.world.PlotTerrain;
import org.jspecify.annotations.NullMarked;

/**
 * Take the road and the walls out from between two plots that are now one.
 *
 * <p>It writes the plot's own ground where the road and the wall were, and nothing above it. The generator
 * already knows what a plot's ground looks like, so this asks {@link PlotTerrain} for it rather than
 * deciding: a merge that laid a different floor from the plots either side of it would be a merge you can
 * see the seam of for ever.
 *
 * <p>It touches only the strip. The builds on the two plots are not this plan's business, and a plan that
 * reached into them would be a merge that flattened what somebody had built against the wall.
 *
 * @param terrain what the generator would write
 * @param strip the road and walls between the two plots
 * @param clearAbove the top of the world, so a wall somebody built along the seam goes with it
 */
@NullMarked
public record MergePlan(PlotTerrain terrain, PlotBounds strip, int clearAbove) implements BlockPlan {

    public MergePlan {
        Objects.requireNonNull(terrain, "terrain");
        Objects.requireNonNull(strip, "strip");
    }

    @Override
    public int lowestY() {
        return terrain.spec().layers().bottomY();
    }

    @Override
    public int highestY() {
        return clearAbove;
    }

    @Override
    public Optional<String> materialAt(int blockX, int y, int blockZ) {
        if (!strip.contains(blockX, blockZ)) {
            // Off the seam. Left alone rather than cleared, because the builds either side of it are not
            // this plan's business and a merge that flattened them would be unforgivable.
            return Optional.empty();
        }
        if (y > terrain.groundY()) {
            // Above the ground: air, so the two walls and anything somebody built on them come down.
            return Optional.of("AIR");
        }
        // The plot's own ground, which is what the generator writes inside a plot. Asked of the terrain so
        // the seam cannot look different from the plots either side of it.
        return Optional.of(terrain.spec().layers().materialAt(y).orElse("AIR"));
    }
}
