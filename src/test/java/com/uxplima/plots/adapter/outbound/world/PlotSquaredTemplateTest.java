package com.uxplima.plots.adapter.outbound.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.uxplima.uxmlib.schematic.Schematic;
import com.uxplima.uxmlib.schematic.nbt.NbtCompound;
import org.junit.jupiter.api.Test;

/**
 * A made-up PlotSquared world of plots 5 wide and roads 5 wide, walls included, all at height 10.
 *
 * <p>Here that is plots of 7 and roads of 3, a cell of 10, and the design puts the plot's corner one column
 * in, so the plot is columns 1 to 7 and the road is 8, 9 and 0. PlotSquared counts from the middle of its
 * road with its lower wall at 2, so its column {@code r} is the design's column {@code r - 1}.
 */
class PlotSquaredTemplateTest {

    private static final String YAML = """
            plot:
              size: 5
              height: 10
              floor: grass_block
              filling: stone:50,andesite:50
              biome: minecraft:forest
            road:
              width: 5
              height: 10
              block: minecraft:polished_andesite
            wall:
              height: 10
              block: stone_slab
              block_claimed: brick_slab
              filling: stone_bricks
            """;

    private static String turn(String state) {
        return state.replace("facing=east", "facing=north");
    }

    private static Schematic laid() {
        Schematic side = Schematic.builder(5, 2, 5)
                .dataVersion(3700)
                .block(0, 0, 0, "minecraft:stone_stairs[facing=east]")
                .block(4, 1, 4, "minecraft:red_wool")
                .build();
        Schematic crossing = Schematic.builder(5, 1, 5)
                .dataVersion(3700)
                .block(2, 0, 2, "minecraft:gold_block")
                .build();
        return PlotSquaredTemplate.assemble(
                PlotSquaredTemplate.settings(YAML), side, crossing, null, PlotSquaredTemplateTest::turn);
    }

    @Test
    void theGridIsThePlotWithItsWallsAndTheRoadWithout() {
        PlotSquaredTemplate.Settings settings = PlotSquaredTemplate.settings(YAML);

        assertThat(settings.plotSize()).isEqualTo(7);
        assertThat(settings.roadSize()).isEqualTo(3);
    }

    @Test
    void theSideRoadLiesAlongOneRoadAndTurnedAlongTheOther() {
        Schematic design = laid();

        assertThat(design.width()).isEqualTo(10);
        assertThat(design.length()).isEqualTo(10);
        assertThat(design.blockAt(7, 0, 2)).isEqualTo("minecraft:stone_stairs[facing=east]");
        assertThat(design.blockAt(2, 0, 1)).isEqualTo("minecraft:stone_stairs[facing=north]");
        assertThat(design.blockAt(1, 1, 6)).isEqualTo("minecraft:red_wool");
        assertThat(design.blockAt(6, 1, 7)).isEqualTo("minecraft:red_wool");
    }

    @Test
    void theIntersectionFillsTheCrossing() {
        assertThat(laid().blockAt(9, 0, 9)).isEqualTo("minecraft:gold_block");
    }

    @Test
    void theInsideOfAPlotIsLeftToTheWorldWhenThereIsNoPlotSchematic() {
        assertThat(laid().blockAt(4, 0, 4)).isEqualTo("minecraft:structure_void");
    }

    @Test
    void theDesignSaysItsGridAndThatItsBottomIsTheGround() {
        NbtCompound note = laid().metadata().compound("UxmPlots").orElseThrow();

        assertThat(note.intValue("PlotSize")).hasValue(7);
        assertThat(note.intValue("RoadSize")).hasValue(3);
        assertThat(note.intValue("PlotX")).hasValue(1);
        assertThat(note.intValue("PlotZ")).hasValue(1);
        assertThat(note.intValue("Ground")).hasValue(0);
    }

    @Test
    void aRoadSchematicSitsOnTheLowestOfTheRoadTheWallAndThePlot() {
        String lowRoad = YAML.replace("  height: 10\n  block: minecraft:polished_andesite", "  height: 4\n  block: x");
        Schematic side = Schematic.builder(5, 1, 5).dataVersion(3700).build();
        Schematic crossing = Schematic.builder(5, 1, 5).dataVersion(3700).build();

        Schematic design = PlotSquaredTemplate.assemble(
                PlotSquaredTemplate.settings(lowRoad), side, crossing, null, PlotSquaredTemplateTest::turn);

        assertThat(design.metadata().compound("UxmPlots").orElseThrow().intValue("Ground"))
                .hasValue(6);
    }

    @Test
    void aMixOfBlocksIsReadAsItsFirst() {
        PlotSquaredTemplate.Settings settings = PlotSquaredTemplate.settings(YAML);

        assertThat(settings.filling()).isEqualTo("stone");
        assertThat(settings.roadBlock()).isEqualTo("polished_andesite");
        assertThat(settings.biome()).isEqualTo("forest");
        assertThat(settings.wallFilling()).isEqualTo("stone_bricks");
    }

    @Test
    void aRoadWithNoRoomForItsWallsIsRefused() {
        assertThatThrownBy(() -> PlotSquaredTemplate.settings("road:\n  width: 1\n"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
