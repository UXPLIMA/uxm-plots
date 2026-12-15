package com.uxplima.plots.adapter.outbound.work;

import java.util.Objects;

import org.bukkit.World;
import org.bukkit.block.Biome;

import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class SetBiome implements BlockTask {

    private static final int CELL = 4;

    private final PlotBounds bounds;
    private final int atY;
    private final Biome biome;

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
