package com.uxplima.plots.domain.work;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.world.PlotTerrain;
import org.jspecify.annotations.NullMarked;

/**
 * Take down what somebody built and leave the ground they laid.
 *
 * <p><b>This is not a reset and the difference is the floor.</b> A reset writes the whole plot back to what
 * the generator would have made, walls and ground included. A clear takes the build down and leaves the
 * ground exactly as it is, which matters the moment an owner can choose their own: somebody who paid for a
 * floor and wants to start their build again should not have to buy the floor a second time.
 *
 * <p>It reaches downward as well as up. A build goes up and a mine goes down, and a plot cleared only above
 * the ground is a plot with a hole in it. So everything under the surface goes back to the bands the
 * generator wrote, and the one layer on top is the one thing left alone.
 *
 * <p>The ring is left alone too. A wall belongs to the world rather than to the build, an owner who clears
 * their plot has said nothing about it, and repainting it here would undo the mark that says the plot is
 * taken.
 *
 * @param terrain what the generator would write, which is where the fill under the ground comes from
 * @param bounds the plot, so the ring around it can be left standing
 * @param ceiling the top of the world, so a tower is taken down
 */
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
            // Air rather than empty. Leaving it alone would leave the build standing, which is the one
            // thing this plan exists to stop. A design's own blocks above the ground come back, because
            // they were never the build.
            return Optional.of(terrain.materialAt(blockX, y, blockZ, false).orElse("AIR"));
        }
        return terrain.materialAt(blockX, y, blockZ, false);
    }
}
