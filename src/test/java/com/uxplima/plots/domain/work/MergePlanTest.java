package com.uxplima.plots.domain.work;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.world.PlotTerrain;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Opening a seam lays the plots' own ground where the road and walls were, clears above it, and touches nothing
 * else.
 *
 * <p>The seam has to be invisible afterwards: a merge that laid a floor different from the plots either side of
 * it is a seam you can see for ever. So the strip's ground is compared, height by height, with what the terrain
 * says the inside of a plot is. And the builds either side are not the plan's business, so every position off the
 * strip is left alone.
 */
final class MergePlanTest {

    private static final PlotWorldSpec WORLD = Worlds.small("creative");
    private static final PlotTerrain TERRAIN = new PlotTerrain(WORLD);
    private static final PlotBounds SEAM =
            WORLD.grid().seamBetween(new PlotCoordinates(0, 0), new PlotCoordinates(1, 0));
    private static final int TOP = 319;

    private final MergePlan plan = new MergePlan(TERRAIN, SEAM, TOP);

    @Test
    @DisplayName("the strip's ground is the ground inside a plot at every height, so the seam cannot be seen")
    void theGroundMatchesThePlots() {
        PlotBounds inside = WORLD.grid().bounds(new PlotCoordinates(0, 0));
        int midX = (inside.minX() + inside.maxX()) / 2;
        int midZ = (inside.minZ() + inside.maxZ()) / 2;
        List<String> differ = new ArrayList<>();
        for (int x = SEAM.minX(); x <= SEAM.maxX(); x++) {
            for (int z = SEAM.minZ(); z <= SEAM.maxZ(); z++) {
                for (int y = plan.lowestY(); y <= TERRAIN.groundY(); y++) {
                    String plotGround = TERRAIN.materialAt(midX, y, midZ, false).orElse("AIR");
                    if (!plan.materialAt(x, y, z).orElseThrow().equalsIgnoreCase(plotGround)) {
                        differ.add(x + "," + y + "," + z);
                    }
                }
            }
        }

        assertThat(differ)
                .describedAs("positions where the seam differs from the plots either side")
                .isEmpty();
    }

    @Test
    @DisplayName("everything above the ground in the strip is cleared, to the top of the world")
    void aboveTheGroundIsCleared() {
        assertThat(plan.highestY()).isEqualTo(TOP);
        assertThat(plan.materialAt(SEAM.minX(), TERRAIN.groundY() + 1, SEAM.minZ()))
                .contains("AIR");
        assertThat(plan.materialAt(SEAM.maxX(), TOP, SEAM.maxZ())).contains("AIR");
    }

    @Test
    @DisplayName("a position off the strip is left alone, at any height")
    void offTheStripIsLeftAlone() {
        assertThat(plan.materialAt(SEAM.minX() - 1, TERRAIN.groundY(), SEAM.minZ()))
                .isEmpty();
        assertThat(plan.materialAt(SEAM.maxX() + 1, TERRAIN.groundY() + 5, SEAM.minZ()))
                .isEmpty();
        assertThat(plan.materialAt(SEAM.minX(), TERRAIN.groundY(), SEAM.maxZ() + 1))
                .isEmpty();
    }
}
