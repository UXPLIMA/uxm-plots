package com.uxplima.plots.domain.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.uxplima.plots.domain.PlotGrid;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * The world as the generator writes it, and as a reset writes it again.
 *
 * <p>The two have to agree exactly, which is why there is one answer and both read it. A plot of eight with
 * a road of two is small enough that every position below can be counted by hand: plot zero runs from 0 to
 * 7, its ring is the blocks at 0 and 7, and the road is 8 and 9.
 */
final class PlotTerrainTest {

    private final PlotWorldSpec spec = new PlotWorldSpec(
            "creative",
            PlotGrid.of(8, 2),
            new WorldLayers(
                    -64,
                    List.of(new WorldLayer("BEDROCK", 1), new WorldLayer("DIRT", 2), new WorldLayer("GRASS_BLOCK", 1))),
            new PlotWalls("SMOOTH_STONE", "STONE_SLAB", "BRICK_SLAB"),
            "SMOOTH_STONE_SLAB",
            "PLAINS",
            0,
            java.util.Map.of(),
            java.util.Set.of(),
            EntityLimits.none(),
            PlotPrice.FREE,
            "",
            ForcedGameMode.NONE,
            PregenPlan.OFF,
            true,
            com.uxplima.plots.domain.VisitPolicy.OPEN,
            java.util.Map.of(),
            java.util.List.of(),
            false);

    private final PlotTerrain terrain = new PlotTerrain(spec);

    /** The ground is at -61 and the block above it is -60. */
    private static final int GROUND = -61;

    private static final int ABOVE = -60;

    @Nested
    @DisplayName("inside a plot")
    final class Inside {

        @Test
        @DisplayName("the surface is the topmost band")
        void thesurfaceIsTheTopBand() {
            assertThat(terrain.materialAt(3, GROUND, 3, false)).contains("GRASS_BLOCK");
        }

        @Test
        @DisplayName("the ground below it is what the layers say")
        void thegroundBelowIsTheLayers() {
            assertThat(terrain.materialAt(3, -62, 3, false)).contains("DIRT");
            assertThat(terrain.materialAt(3, -64, 3, false)).contains("BEDROCK");
        }

        @Test
        @DisplayName("nothing stands above the surface, because that is where a player builds")
        void nothingStandsAboveTheSurface() {
            assertThat(terrain.materialAt(3, ABOVE, 3, false)).isEmpty();
        }
    }

    @Nested
    @DisplayName("the ring around a plot")
    final class Ring {

        @Test
        @DisplayName("the outermost blocks of a plot carry the wall")
        void theRingCarriesTheWall() {
            assertThat(terrain.materialAt(0, GROUND, 3, false)).contains("SMOOTH_STONE");
            assertThat(terrain.materialAt(7, GROUND, 3, false)).contains("SMOOTH_STONE");
            assertThat(terrain.materialAt(3, 0 - 61, 0, false)).contains("SMOOTH_STONE");
        }

        @Test
        @DisplayName("an unclaimed plot wears one block on top and a claimed plot wears another")
        void thetopSaysWhetherItIsTaken() {
            assertThat(terrain.materialAt(0, ABOVE, 3, false)).contains("STONE_SLAB");
            assertThat(terrain.materialAt(0, ABOVE, 3, true)).contains("BRICK_SLAB");
        }

        @Test
        @DisplayName("only the top block of the ring changes when a plot is claimed")
        void onlyTheTopChanges() {
            assertThat(terrain.materialAt(0, GROUND, 3, true)).contains("SMOOTH_STONE");
            assertThat(terrain.materialAt(0, -62, 3, true)).contains("DIRT");
        }

        @Test
        @DisplayName("the plugin can tell which block is the one a claim repaints")
        void thewallTopIsRecognised() {
            assertThat(terrain.isWallTop(0, ABOVE, 3)).isTrue();
            assertThat(terrain.isWallTop(3, ABOVE, 3)).isFalse();
            assertThat(terrain.isWallTop(0, GROUND, 3)).isFalse();
            assertThat(terrain.isWallTop(8, ABOVE, 3)).isFalse();
        }
    }

    @Nested
    @DisplayName("the road")
    final class Road {

        @Test
        @DisplayName("the road wears its own surface")
        void theroadWearsItsOwnSurface() {
            assertThat(terrain.materialAt(8, GROUND, 8, false)).contains("SMOOTH_STONE_SLAB");
            assertThat(terrain.materialAt(9, GROUND, 3, false)).contains("SMOOTH_STONE_SLAB");
        }

        @Test
        @DisplayName("the ground under the road is the same ground as everywhere else")
        void thegroundUnderTheRoadIsTheSame() {
            assertThat(terrain.materialAt(8, -62, 8, false)).contains("DIRT");
            assertThat(terrain.materialAt(8, -64, 8, false)).contains("BEDROCK");
        }

        @Test
        @DisplayName("nothing stands on the road, so a player walks it")
        void nothingStandsOnTheRoad() {
            assertThat(terrain.materialAt(8, ABOVE, 8, false)).isEmpty();
            assertThat(terrain.materialAt(8, ABOVE, 8, true)).isEmpty();
        }
    }

    @Nested
    @DisplayName("the negative side of the map")
    final class NegativeSide {

        @Test
        @DisplayName("a plot below zero is built exactly like one above it")
        void anegativePlotLooksTheSame() {
            // Plot (-1, -1) runs from -10 to -3, so its ring is at -10 and -3.
            assertThat(terrain.materialAt(-6, GROUND, -6, false)).contains("GRASS_BLOCK");
            assertThat(terrain.materialAt(-10, GROUND, -6, false)).contains("SMOOTH_STONE");
            assertThat(terrain.materialAt(-3, ABOVE, -6, false)).contains("STONE_SLAB");
            assertThat(terrain.materialAt(-1, GROUND, -1, false)).contains("SMOOTH_STONE_SLAB");
        }
    }

    @Test
    @DisplayName("above the wall and below the world are both air, wherever the column is")
    void outsideTheWorldIsAir() {
        assertThat(terrain.materialAt(0, ABOVE + 1, 0, false)).isEmpty();
        assertThat(terrain.materialAt(3, ABOVE + 1, 3, false)).isEmpty();
        assertThat(terrain.materialAt(8, ABOVE + 1, 8, false)).isEmpty();
        assertThat(terrain.materialAt(3, -65, 3, false)).isEmpty();
    }

    @Test
    @DisplayName("the heights it reports are the heights it paints")
    void theheightsAgree() {
        assertThat(terrain.groundY()).isEqualTo(GROUND);
        assertThat(terrain.wallTopY()).isEqualTo(ABOVE);
    }
}
