package com.uxplima.plots.domain.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotGrid;
import com.uxplima.plots.domain.VisitPolicy;
import com.uxplima.plots.domain.work.ClearPlan;
import com.uxplima.plots.domain.work.MarkerPlan;
import com.uxplima.plots.domain.work.MergePlan;
import com.uxplima.plots.domain.work.ResetPlan;
import com.uxplima.plots.domain.work.SeamPlan;
import org.junit.jupiter.api.Test;

/**
 * A world with a design: plots of 5 and roads of 3, so a cell is 8 wide, with the ground at y 2 and the top
 * of the walls at y 3. The design puts the plot one column and one row in, so its column 0 is the last road
 * column before a plot, and its layer 1 is the ground.
 */
class WorldDesignTerrainTest {

    private static final int PLOT = 5;
    private static final int ROAD = 3;

    private static WorldDesign.Builder design() {
        return WorldDesign.builder("city", PLOT, ROAD, 1, 1, 1, 4);
    }

    private static PlotWorldSpec world(WorldDesign design) {
        return world(design, List.of(new WorldLayer("stone", 2), new WorldLayer("grass_block", 1)));
    }

    private static PlotWorldSpec world(WorldDesign design, List<WorldLayer> layers) {
        return new PlotWorldSpec(
                "plots",
                PlotGrid.of(PLOT, ROAD),
                new WorldLayers(0, layers),
                new PlotWalls("smooth_stone", "stone_slab", "brick_slab"),
                "gravel",
                "plains",
                0,
                Map.of(),
                Set.of(),
                EntityLimits.none(),
                PlotPrice.FREE,
                "",
                ForcedGameMode.NONE,
                PregenPlan.OFF,
                true,
                false,
                VisitPolicy.DEFAULT,
                Map.of(),
                List.of(),
                false,
                design);
    }

    private static PlotTerrain terrain(WorldDesign design) {
        return new PlotTerrain(world(design));
    }

    @Test
    void aDesignedBlockStandsInEveryCellOnBothSidesOfZero() {
        PlotTerrain terrain =
                terrain(design().block(6, 1, 6, "minecraft:oak_planks").build());

        assertThat(terrain.materialAt(5, 2, 5, false)).contains("minecraft:oak_planks");
        assertThat(terrain.materialAt(5 + 8, 2, 5 - 16, false)).contains("minecraft:oak_planks");
        assertThat(terrain.materialAt(-3, 2, -3, false)).contains("minecraft:oak_planks");
    }

    @Test
    void whereTheDesignSaysNothingThePlainWorldStands() {
        PlotTerrain terrain =
                terrain(design().block(6, 1, 6, "minecraft:oak_planks").build());

        assertThat(terrain.materialAt(5, 2, 0, false)).contains("gravel");
        assertThat(terrain.materialAt(2, 2, 2, false)).contains("grass_block");
        assertThat(terrain.materialAt(2, 0, 2, false)).contains("stone");
    }

    @Test
    void aDesignsAirIsNamedSoItCutsIntoTheGround() {
        PlotTerrain terrain = terrain(design().block(6, 1, 6, "minecraft:air").build());

        assertThat(terrain.materialAt(5, 2, 5, false)).contains("minecraft:air");
        assertThat(terrain.materialAt(5, 3, 5, false)).isEmpty();
    }

    @Test
    void aDesignMovesWithTheGroundOfTheWorldItIsLaidOver() {
        WorldDesign design = design().block(6, 1, 6, "minecraft:oak_planks").build();
        PlotTerrain deeper =
                new PlotTerrain(world(design, List.of(new WorldLayer("stone", 10), new WorldLayer("grass_block", 1))));

        assertThat(deeper.materialAt(5, 10, 5, false)).contains("minecraft:oak_planks");
        assertThat(deeper.materialAt(5, 2, 5, false)).contains("stone");
    }

    @Test
    void aDesignReachesAboveTheWallsAndBelowTheLayers() {
        PlotTerrain shallow = terrain(design().block(0, 0, 0, "minecraft:stone").build());
        PlotTerrain deep = terrain(WorldDesign.builder("deep", PLOT, ROAD, 1, 1, 5, 12)
                .block(0, 0, 0, "minecraft:stone")
                .build());

        assertThat(shallow.lowestY()).isZero();
        assertThat(shallow.highestY()).isEqualTo(4);
        assertThat(deep.lowestY()).isEqualTo(-3);
        assertThat(deep.highestY()).isEqualTo(8);
    }

    @Test
    void aBlockOfTheUnclaimedTopOnAPlotsEdgeIsAClaimMarker() {
        PlotTerrain terrain = terrain(design().block(1, 2, 3, "minecraft:stone_slab[type=bottom,waterlogged=false]")
                .block(1, 2, 4, "minecraft:stone_bricks")
                .build());

        assertThat(terrain.isClaimMarker(0, 3, 2)).isTrue();
        assertThat(terrain.materialAt(0, 3, 2, false)).contains("minecraft:stone_slab[type=bottom,waterlogged=false]");
        assertThat(terrain.materialAt(0, 3, 2, true)).contains("brick_slab");
        assertThat(terrain.isClaimMarker(0, 3, 3)).isFalse();
        assertThat(terrain.materialAt(0, 3, 3, true)).contains("minecraft:stone_bricks");
    }

    @Test
    void anEdgeTheDesignLeavesAloneKeepsThePlainMarker() {
        PlotTerrain terrain =
                terrain(design().block(6, 1, 6, "minecraft:oak_planks").build());

        assertThat(terrain.isClaimMarker(0, 3, 2)).isTrue();
        assertThat(terrain.materialAt(0, 3, 2, true)).contains("brick_slab");
    }

    @Test
    void aClaimRepaintsTheMarkersAndNothingElse() {
        WorldDesign design = design().block(1, 2, 3, "minecraft:stone_slab[type=bottom,waterlogged=false]")
                .block(1, 2, 4, "minecraft:stone_bricks")
                .build();
        PlotTerrain terrain = terrain(design);
        PlotBounds plot = PlotGrid.of(PLOT, ROAD).bounds(new PlotCoordinates(0, 0));
        MarkerPlan claim = new MarkerPlan(terrain, plot, true);

        assertThat(claim.materialAt(0, 3, 2)).contains("brick_slab");
        assertThat(claim.materialAt(0, 3, 3)).isEmpty();
        assertThat(claim.materialAt(2, 2, 2)).isEmpty();
        assertThat(claim.materialAt(0, 3, 0)).contains("brick_slab");
    }

    @Test
    void aResetPutsTheDesignBack() {
        PlotTerrain terrain = terrain(design().block(3, 2, 3, "minecraft:poppy").build());
        ResetPlan reset = new ResetPlan(terrain, false, 0, 20);

        assertThat(reset.materialAt(2, 3, 2)).contains("minecraft:poppy");
        assertThat(reset.materialAt(2, 4, 2)).contains("AIR");
    }

    @Test
    void aClearKeepsTheFloorAndPutsTheDesignAboveItBack() {
        PlotTerrain terrain = terrain(design().block(3, 2, 3, "minecraft:poppy").build());
        PlotBounds plot = PlotGrid.of(PLOT, ROAD).bounds(new PlotCoordinates(0, 0));
        ClearPlan clear = new ClearPlan(terrain, plot, 20);

        assertThat(clear.materialAt(2, 3, 2)).contains("minecraft:poppy");
        assertThat(clear.materialAt(2, 2, 2)).isEmpty();
        assertThat(clear.materialAt(1, 4, 1)).contains("AIR");
    }

    @Test
    void aRoadPutBackGetsTheDesignUpToItsTop() {
        PlotTerrain terrain = terrain(design().block(6, 3, 6, "minecraft:lantern[hanging=false,waterlogged=false]")
                .build());
        PlotBounds strip = new PlotBounds(5, 0, 7, 4);
        SeamPlan seam = new SeamPlan(terrain, strip, false);

        assertThat(seam.highestY()).isEqualTo(4);
        assertThat(seam.materialAt(5, 4, 5)).isEmpty();
        assertThat(seam.materialAt(5, 4, 4)).isEmpty();
        assertThat(new SeamPlan(terrain, new PlotBounds(5, 0, 7, 7), false).materialAt(5, 4, 5))
                .contains("minecraft:lantern[hanging=false,waterlogged=false]");
    }

    @Test
    void aMergeFillsTheRoadWithWhatTheMiddleOfAPlotIs() {
        WorldDesign island = design().block(3, 0, 3, "minecraft:dirt")
                .block(3, 1, 3, "minecraft:moss_block")
                .build();
        PlotTerrain terrain = terrain(island);
        PlotBounds road = new PlotBounds(5, 0, 7, 4);
        MergePlan merge = new MergePlan(terrain, road, 20, List.of(new PlotBounds(0, 0, 12, 4)));

        assertThat(merge.materialAt(6, 2, 2)).contains("minecraft:moss_block");
        assertThat(merge.materialAt(6, 1, 2)).contains("minecraft:dirt");
        assertThat(merge.materialAt(6, 0, 2)).contains("stone");
        assertThat(merge.materialAt(6, 3, 2)).contains("AIR");
    }

    @Test
    void anIslandAMergeHungBetweenTwoPlotsGoesWhenTheyPart() {
        // The design reaches two layers under the world's floor, as an island under a floating plot does.
        WorldDesign sky = WorldDesign.builder("sky", PLOT, ROAD, 1, 1, 3, 6)
                .block(3, 0, 3, "minecraft:stone")
                .build();
        PlotTerrain terrain = terrain(sky);
        PlotBounds road = new PlotBounds(5, 0, 7, 4);

        assertThat(new MergePlan(terrain, road, 20, List.of(new PlotBounds(0, 0, 12, 4))).materialAt(6, -1, 2))
                .contains("minecraft:stone");
        assertThat(new SeamPlan(terrain, road, false).materialAt(6, -1, 2)).contains("AIR");
        assertThat(new SeamPlan(terrain, road, false).materialAt(6, 3, 2)).isEmpty();
    }

    @Test
    void theWallAMergeClosedTheRoadWithGoesWhenThePlotsPart() {
        PlotTerrain terrain = terrain(design().build());
        PlotBounds seam = PlotGrid.of(PLOT, ROAD).seamBetween(new PlotCoordinates(0, 0), new PlotCoordinates(1, 0));
        SeamPlan part = new SeamPlan(terrain, seam, true);

        assertThat(part.materialAt(6, 3, 0)).contains("AIR");
        assertThat(part.materialAt(6, 3, 4)).contains("AIR");
        assertThat(part.materialAt(6, 3, 2)).isEmpty();
        assertThat(part.materialAt(4, 3, 0)).contains("brick_slab");
    }

    @Test
    void aResetReachesUnderAFloatingIsland() {
        ResetPlan reset = new ResetPlan(terrain(design().build()), false, -16, 20);

        assertThat(reset.lowestY()).isEqualTo(-16);
        assertThat(reset.materialAt(2, -10, 2)).contains("AIR");
    }

    @Test
    void aDesignFitsOnlyTheGridItWasMadeFor() {
        WorldDesign design = design().block(0, 0, 0, "minecraft:stone").build();

        assertThat(design.fits(PLOT, ROAD)).isTrue();
        assertThat(design.fits(PLOT + 1, ROAD)).isFalse();
        assertThat(design.cellSize()).isEqualTo(8);
    }

    @Test
    void aDesignWhosePlotIsOutsideItIsRefused() {
        assertThatThrownBy(() -> WorldDesign.builder("odd", PLOT, ROAD, 8, 0, 0, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aColumnCanCarryABiomeOfItsOwn() {
        PlotTerrain terrain = terrain(design().biome(6, 6, "minecraft:river").build());

        assertThat(terrain.designedBiomeAt(5, 5)).contains("minecraft:river");
        assertThat(terrain.designedBiomeAt(5 + 8, 5)).contains("minecraft:river");
        assertThat(terrain.designedBiomeAt(2, 2)).isEqualTo(Optional.empty());
    }

    @Test
    void thePlainWorldUnderADesignIsTheWorldWithoutIt() {
        PlotTerrain plain =
                terrain(design().block(6, 1, 6, "minecraft:oak_planks").build()).plain();

        assertThat(plain.materialAt(5, 2, 5, false)).contains("gravel");
        assertThat(plain.highestY()).isEqualTo(3);
    }

    @Test
    void aWorldWithNoDesignIsThePlainWorld() {
        PlotTerrain plain = terrain(WorldDesign.NONE);

        assertThat(plain.lowestY()).isZero();
        assertThat(plain.highestY()).isEqualTo(3);
        assertThat(plain.materialAt(5, 2, 5, false)).contains("gravel");
        assertThat(plain.isClaimMarker(0, 3, 2)).isTrue();
    }
}
