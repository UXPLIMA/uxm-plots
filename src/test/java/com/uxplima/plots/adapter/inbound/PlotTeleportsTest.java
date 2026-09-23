package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.bukkit.Material;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Where a player is put down when they are sent to a plot.
 *
 * <p>Room to stand was only passable, and lava and fire are passable: a plot with a lava pool at its middle put
 * every visitor into it. A landing is two blocks that do no harm over a floor that does none.
 */
final class PlotTeleportsTest {

    private static final int GROUND = 65;
    private static final int CEILING = 318;

    /** What a player can stand in, as the server answers it. */
    private static final Set<Material> PASSABLE =
            Set.of(Material.AIR, Material.LAVA, Material.FIRE, Material.WATER, Material.SHORT_GRASS);

    private final Map<Integer, Material> blocks = new HashMap<>();

    private final PlotTeleports.Column column = new PlotTeleports.Column() {
        @Override
        public boolean passable(int y) {
            return PASSABLE.contains(type(y));
        }

        @Override
        public Material type(int y) {
            return blocks.getOrDefault(y, y < GROUND ? Material.GRASS_BLOCK : Material.AIR);
        }
    };

    @Test
    @DisplayName("a plot nobody has built on puts them on its ground")
    void anEmptyPlotIsItsGround() {
        assertThat(PlotTeleports.standingHeight(column, GROUND, CEILING)).isEqualTo(GROUND);
    }

    @Test
    @DisplayName("a lava pool at the middle is walked over, not landed in")
    void lavaIsNotALanding() {
        blocks.put(GROUND, Material.LAVA);
        blocks.put(GROUND + 1, Material.LAVA);
        blocks.put(GROUND + 2, Material.STONE);

        assertThat(PlotTeleports.standingHeight(column, GROUND, CEILING))
                .describedAs("on the stone over the pool, with room above it")
                .isEqualTo(GROUND + 3);
    }

    @Test
    @DisplayName("a floor of magma is not stood on, and a doorway under a roof is")
    void harmfulFloorsAreSkipped() {
        blocks.put(GROUND - 1, Material.MAGMA_BLOCK);
        blocks.put(GROUND + 2, Material.OAK_PLANKS);

        assertThat(PlotTeleports.standingHeight(column, GROUND, CEILING))
                .describedAs("the planks two up are the first floor that does not burn")
                .isEqualTo(GROUND + 3);

        blocks.clear();
        blocks.put(GROUND + 2, Material.OAK_PLANKS);
        assertThat(PlotTeleports.standingHeight(column, GROUND, CEILING))
                .describedAs("a hall with a roof two blocks up is stood in, not on")
                .isEqualTo(GROUND);
    }
}
