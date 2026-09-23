package com.uxplima.plots.adapter.outbound.work;

import static org.assertj.core.api.Assertions.assertThat;

import org.bukkit.World;
import org.bukkit.block.Biome;

import com.uxplima.plots.domain.PlotBounds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

/**
 * A biome is laid over a plot's whole column, ring included, and over nothing beyond it.
 *
 * <p>The queue hands the task one height, and the task writes the column it was handed at every fourth height,
 * which is every cell the server keeps. A column left with the world's biome in one cell would show as a stripe
 * of other weather or grass; a column past the plot's edge written over would be the neighbour's plot changing
 * colour; and a second pass over a column already done must say nothing changed.
 */
final class SetBiomeTest {

    private static final PlotBounds PLOT = new PlotBounds(0, 0, 7, 7);

    private World world;

    @BeforeEach
    void setUp() {
        world = MockBukkit.mock().addSimpleWorld("creative");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a column of the plot takes the biome at every cell from the bottom of the world to the top")
    void theWholeColumn() {
        SetBiome task = new SetBiome(PLOT, 64, Biome.DESERT);

        assertThat(task.visit(world, 3, 64, 3)).isTrue();

        for (int cell = world.getMinHeight(); cell < world.getMaxHeight(); cell += 4) {
            assertThat(world.getBiome(3, cell, 3))
                    .describedAs("the cell at %d", cell)
                    .isEqualTo(Biome.DESERT);
        }
    }

    @Test
    @DisplayName("the ring is part of the plot, and the road beside it is not")
    void theRingAndNotTheRoad() {
        SetBiome task = new SetBiome(PLOT, 64, Biome.DESERT);
        Biome before = world.getBiome(8, 64, 3);

        assertThat(task.visit(world, 7, 64, 3)).isTrue();
        assertThat(task.visit(world, 8, 64, 3)).isFalse();

        assertThat(world.getBiome(7, 64, 3)).isEqualTo(Biome.DESERT);
        assertThat(world.getBiome(8, 64, 3)).isEqualTo(before);
    }

    @Test
    @DisplayName("a column already holding the biome reports nothing changed")
    void aSecondPassChangesNothing() {
        SetBiome task = new SetBiome(PLOT, 64, Biome.DESERT);
        task.visit(world, 3, 64, 3);

        assertThat(task.visit(world, 3, 64, 3)).isFalse();
    }

    @Test
    @DisplayName("the queue is asked to walk one height only, whatever the plot's height")
    void oneHeight() {
        SetBiome task = new SetBiome(PLOT, 64, Biome.DESERT);

        assertThat(task.lowestY()).isEqualTo(64);
        assertThat(task.highestY()).isEqualTo(64);
    }
}
