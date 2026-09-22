package com.uxplima.plots.adapter.outbound.work;

import java.util.Objects;

import org.bukkit.World;
import org.bukkit.block.Biome;

import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

/**
 * Put one biome on a whole plot.
 *
 * <p>The only job in this plugin that writes no block, which is why it is a {@link BlockTask} of its own
 * and not a plan. A plan says what a position should be made of, and a biome is not made of anything: it is
 * the colour of the grass, the colour of the water, the weather and what spawns.
 *
 * <p><b>One visit per column, and the column is written inside it.</b> The queue walks a height range, and a
 * range spanning the world would mean visiting every block of a plot to set something that is not per
 * block. So the range is one height, and each visit writes the column it was handed. The server keeps
 * biomes in cells of four, so every fourth height covers every cell and three quarters of the writes are
 * not made at all.
 *
 * <p>The ring is included. The wall around a plot is part of the plot, and a plot whose biome stopped at
 * its own edge would have a ring of the world's biome around it that nobody asked for.
 *
 * <p>A cell already holding the biome is left alone, the same way a block already of the right material is,
 * so laying the same biome twice reports nothing changed rather than the size of the plot.
 */
@NullMarked
public final class SetBiome implements BlockTask {

    /** How tall one biome cell is. Writing every fourth height covers every cell exactly once. */
    private static final int CELL = 4;

    private final PlotBounds bounds;
    private final int atY;
    private final Biome biome;

    /**
     * @param bounds the plot, ring included
     * @param atY the one height the queue hands this task, which is the ground
     * @param biome what to put there
     */
    public SetBiome(PlotBounds bounds, int atY, Biome biome) {
        this.bounds = Objects.requireNonNull(bounds, "bounds");
        this.atY = atY;
        this.biome = Objects.requireNonNull(biome, "biome");
    }

    @Override
    public int lowestY() {
        return atY;
    }

    @Override
    public int highestY() {
        return atY;
    }

    @Override
    public boolean visit(World world, int blockX, int y, int blockZ) {
        if (!bounds.contains(blockX, blockZ)) {
            return false;
        }
        boolean changed = false;
        for (int cell = world.getMinHeight(); cell < world.getMaxHeight(); cell += CELL) {
            if (world.getBiome(blockX, cell, blockZ) != biome) {
                world.setBiome(blockX, cell, blockZ, biome);
                changed = true;
            }
        }
        return changed;
    }
}
