package com.uxplima.plots.domain.work;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.world.PlotTerrain;
import org.jspecify.annotations.NullMarked;

/**
 * Put a plot back exactly as the generator made it.
 *
 * <p>It reads {@link PlotTerrain}, which is the same answer the generator wrote the chunks from. That is
 * the whole reason the terrain is its own type: a reset written separately would drift from the generator
 * and leave a reset plot looking nothing like its neighbours, which is the defect every product in this
 * market has shipped at least once.
 *
 * <p>It reaches from the bottom of the world to the top, because a build goes upward and a mine goes down,
 * and a reset that only touched the ground would leave both.
 *
 * @param terrain what the generator would write
 * @param claimed whether the plot has an owner, which decides the one block on top of its wall
 * @param floor the bottom of the world, so a build hanging under a floating island goes too
 * @param ceiling the top of the world, so a tower is taken down
 */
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
        // Air rather than empty: leaving a block alone would leave the build standing, and this plan's
        // whole job is that it does not.
        return Optional.of(terrain.materialAt(blockX, y, blockZ, claimed).orElse("AIR"));
    }
}
