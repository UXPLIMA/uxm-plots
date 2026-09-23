package com.uxplima.plots.domain.work;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotGrid;
import com.uxplima.plots.domain.world.PlotTerrain;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** What each operation says the world should look like when it is done. */
final class PlansTest {

    private final PlotTerrain terrain = new PlotTerrain(Worlds.small("creative"));

    /** Plot (0, 0) of a world of eight with a road of two. */
    private final PlotBounds plot = PlotGrid.of(8, 2).bounds(new com.uxplima.plots.domain.PlotCoordinates(0, 0));

    @Nested
    @DisplayName("a reset")
    final class Reset {

        private final ResetPlan plan = new ResetPlan(terrain, true, 100);

        @Test
        @DisplayName("says air above the plot, so a tower comes down")
        void atowerComesDown() {
            assertThat(plan.materialAt(3, 50, 3)).contains("AIR");
            assertThat(plan.materialAt(3, 100, 3)).contains("AIR");
        }

        @Test
        @DisplayName("says the ground the generator laid, so a mine is filled in")
        void aminIsFilledIn() {
            assertThat(plan.materialAt(3, -62, 3)).contains("DIRT");
            assertThat(plan.materialAt(3, -64, 3)).contains("BEDROCK");
            assertThat(plan.materialAt(3, -61, 3)).contains("GRASS_BLOCK");
        }

        @Test
        @DisplayName("keeps the wall, and keeps it wearing the claimed block")
        void thewallComesBackClaimed() {
            assertThat(plan.materialAt(0, -61, 3)).contains("SMOOTH_STONE");
            assertThat(plan.materialAt(0, -60, 3)).contains("BRICK_SLAB");
            assertThat(new ResetPlan(terrain, false, 100).materialAt(0, -60, 3)).contains("STONE_SLAB");
        }

        @Test
        @DisplayName("reaches from the bottom of the world to the ceiling it was given")
        void itreachesTheWholeColumn() {
            assertThat(plan.lowestY()).isEqualTo(-64);
            assertThat(plan.highestY()).isEqualTo(100);
        }
    }

    @Nested
    @DisplayName("a floor")
    final class Floor {

        private final FloorPlan plan = new FloorPlan(plot, -61, List.of("STONE", "OAK_PLANKS"), 1);

        @Test
        @DisplayName("touches one layer and leaves everything else alone")
        void ittouchesOneLayer() {
            assertThat(plan.materialAt(3, -61, 3)).isPresent();
            assertThat(plan.materialAt(3, -60, 3)).isEmpty();
            assertThat(plan.materialAt(3, -62, 3)).isEmpty();
        }

        @Test
        @DisplayName("leaves the ring to the wall")
        void itleavesTheRingAlone() {
            assertThat(plan.materialAt(0, -61, 3)).isEmpty();
            assertThat(plan.materialAt(7, -61, 3)).isEmpty();
            assertThat(plan.materialAt(1, -61, 1)).isPresent();
        }

        @Test
        @DisplayName("repeats, so a checkerboard is a checkerboard")
        void itcheckers() {
            assertThat(plan.materialAt(1, -61, 1)).contains("STONE");
            assertThat(plan.materialAt(2, -61, 1)).contains("OAK_PLANKS");
            assertThat(plan.materialAt(1, -61, 2)).contains("OAK_PLANKS");
            assertThat(plan.materialAt(2, -61, 2)).contains("STONE");
        }

        @Test
        @DisplayName("a wider square repeats more slowly, and the squares start at the plot's corner")
        void awiderSquareRepeatsSlowly() {
            FloorPlan wide = new FloorPlan(plot, -61, List.of("STONE", "OAK_PLANKS"), 2);

            // With a square of two the columns are 0 and 1, then 2 and 3, counted from the plot's own
            // corner. So x 1 is still the first square and x 2 opens the second.
            assertThat(wide.materialAt(1, -61, 1)).contains("STONE");
            assertThat(wide.materialAt(2, -61, 1)).contains("OAK_PLANKS");
            assertThat(wide.materialAt(3, -61, 1)).contains("OAK_PLANKS");
            assertThat(wide.materialAt(4, -61, 1)).contains("STONE");
        }

        @Test
        @DisplayName("a pattern of nothing and a square of nothing are both refused")
        void anemptyPatternIsRefused() {
            assertThatThrownBy(() -> new FloorPlan(plot, 0, List.of(), 1)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new FloorPlan(plot, 0, List.of("STONE"), 0))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("a wall")
    final class Wall {

        @Test
        @DisplayName("touches the ring and nothing inside it")
        void ittouchesTheRing() {
            WallPlan plan = new WallPlan(plot, -61, List.of("STONE"), List.of("STONE_SLAB"), 1);

            assertThat(plan.materialAt(0, -61, 3)).contains("STONE");
            assertThat(plan.materialAt(0, -60, 3)).contains("STONE_SLAB");
            assertThat(plan.materialAt(3, -61, 3)).isEmpty();
        }

        @Test
        @DisplayName("the claim repaints one block, which is what keeps it from being a chunk rewrite")
        void aclaimRepaintsOneBlock() {
            WallPlan plan = WallPlan.justTheTop(plot, -61, "BRICK_SLAB");

            assertThat(plan.materialAt(0, -60, 3)).contains("BRICK_SLAB");
            assertThat(plan.materialAt(0, -61, 3)).isEmpty();
            assertThat(plan.lowestY()).isEqualTo(-61);
            assertThat(plan.highestY()).isEqualTo(-60);
        }

        @Test
        @DisplayName("the ring carries a pattern, the same way the ground does")
        void theringCarriesAPattern() {
            WallPlan plan = new WallPlan(plot, -61, List.of("STONE", "ANDESITE"), List.of(), 1);

            // Counted from the plot's own corner, so the same pattern lands the same way on every plot
            // rather than being cut differently depending on where the plot sits.
            assertThat(plan.materialAt(0, -61, 0)).contains("STONE");
            assertThat(plan.materialAt(0, -61, 1)).contains("ANDESITE");
            assertThat(plan.materialAt(0, -61, 2)).contains("STONE");
        }

        @Test
        @DisplayName("a tile widens the run, so a coarse ring is one number and not a longer list")
        void atileWidensTheRun() {
            WallPlan plan = new WallPlan(plot, -61, List.of("STONE", "ANDESITE"), List.of(), 2);

            assertThat(plan.materialAt(0, -61, 0)).contains("STONE");
            assertThat(plan.materialAt(0, -61, 1)).contains("STONE");
            assertThat(plan.materialAt(0, -61, 2)).contains("ANDESITE");
        }

        @Test
        @DisplayName("a face left out of the plan is left standing, which is how a border is laid alone")
        void anemptyListLeavesThatHeight() {
            WallPlan border = new WallPlan(plot, -61, List.of(), List.of("QUARTZ_SLAB"), 1);

            assertThat(border.materialAt(0, -61, 3))
                    .describedAs("an owner laying a border has said nothing about the wall under it, and"
                            + " a plan that wrote both would take down a wall they had paid for")
                    .isEmpty();
            assertThat(border.materialAt(0, -60, 3)).contains("QUARTZ_SLAB");
        }

        @Test
        @DisplayName("a wall plan that changes nothing is refused")
        void anemptyWallIsRefused() {
            assertThatThrownBy(() -> new WallPlan(plot, 0, List.of(), List.of(), 1))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("a face laid over a merged build")
    final class OverAMerge {

        /** Two plots side by side and the road between them: x 0 to 7, the road 8 and 9, then 10 to 17. */
        private final com.uxplima.plots.domain.BuildShape both =
                new com.uxplima.plots.domain.BuildShape(PlotGrid.of(8, 2)
                        .piecesOf(List.of(
                                new com.uxplima.plots.domain.PlotCoordinates(0, 0),
                                new com.uxplima.plots.domain.PlotCoordinates(1, 0))));

        @Test
        @DisplayName("a wall goes round the build, and not across the road the merge opened")
        void aWallGoesRoundTheBuild() {
            WallPlan west = new WallPlan(plot, -61, List.of("STONE"), List.of(), 1, both);
            WallPlan road = new WallPlan(new PlotBounds(8, 0, 9, 7), -61, List.of("STONE"), List.of(), 1, both);

            assertThat(west.materialAt(0, -61, 3))
                    .describedAs("the build's west edge")
                    .contains("STONE");
            assertThat(west.materialAt(7, -61, 3))
                    .describedAs("where the square's wall stood, facing the road into the rest of the build")
                    .isEmpty();
            assertThat(road.materialAt(8, -61, 0))
                    .describedAs("the road's north end is the build's edge too")
                    .contains("STONE");
            assertThat(road.materialAt(8, -61, 3))
                    .describedAs("the middle of the road is inside")
                    .isEmpty();
        }

        @Test
        @DisplayName("a floor runs across the old wall line and the road, and stops at the build's edge")
        void aFloorRunsAcross() {
            FloorPlan west = new FloorPlan(plot, -61, List.of("OAK_PLANKS"), 1, both);
            FloorPlan road = new FloorPlan(new PlotBounds(8, 0, 9, 7), -61, List.of("OAK_PLANKS"), 1, both);

            assertThat(west.materialAt(7, -61, 3)).contains("OAK_PLANKS");
            assertThat(road.materialAt(8, -61, 3)).contains("OAK_PLANKS");
            assertThat(west.materialAt(0, -61, 3))
                    .describedAs("the build's own wall")
                    .isEmpty();
            assertThat(west.materialAt(8, -61, 3))
                    .describedAs("each piece writes its own ground, so two walks never write one block")
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("the road put back between two plots that were one")
    final class SeamPutBack {

        @Test
        @DisplayName("paints each wall as its own plot stands, so a released plot does not read as taken")
        void eachWallAsItsOwnPlot() {
            com.uxplima.plots.domain.world.PlotWorldSpec world = Worlds.small("creative");
            PlotTerrain terrain = new PlotTerrain(world);
            com.uxplima.plots.domain.PlotCoordinates kept = new com.uxplima.plots.domain.PlotCoordinates(1, 0);
            SeamPlan plan = new SeamPlan(
                    terrain,
                    world.grid().seamBetween(new com.uxplima.plots.domain.PlotCoordinates(0, 0), kept),
                    kept::equals);
            int top = terrain.wallTopY();

            assertThat(plan.materialAt(7, top, 3))
                    .describedAs("the released plot's wall")
                    .isEqualTo(terrain.materialAt(7, top, 3, false));
            assertThat(plan.materialAt(10, top, 3))
                    .describedAs("the kept plot's wall")
                    .isEqualTo(terrain.materialAt(10, top, 3, true));
            assertThat(terrain.materialAt(7, top, 3, false))
                    .describedAs("which only means something if the two colours differ in this world")
                    .isNotEqualTo(terrain.materialAt(7, top, 3, true));
        }
    }
}
