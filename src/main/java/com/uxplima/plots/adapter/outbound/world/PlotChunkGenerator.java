package com.uxplima.plots.adapter.outbound.world;

import java.util.Objects;
import java.util.Random;

import org.bukkit.Material;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import com.uxplima.plots.domain.world.PlotWorldSpec;

public final class PlotChunkGenerator extends ChunkGenerator {

    private static final int CHUNK = 16;

    private final TerrainPalette palette;
    private final BiomeProvider biomes;

    public PlotChunkGenerator(TerrainPalette palette, BiomeProvider biomes) {
        this.palette = Objects.requireNonNull(palette, "palette");
        this.biomes = Objects.requireNonNull(biomes, "biomes");
    }

    public PlotWorldSpec spec() {
        return palette.terrain().spec();
    }

    @Override
    public void generateSurface(WorldInfo world, Random random, int chunkX, int chunkZ, ChunkData chunk) {
        int bottomY = Math.max(palette.lowestY(), chunk.getMinHeight());
        int topY = Math.min(palette.highestY(), chunk.getMaxHeight() - 1);
        for (int localX = 0; localX < CHUNK; localX++) {
            int blockX = chunkX * CHUNK + localX;
            for (int localZ = 0; localZ < CHUNK; localZ++) {
                int blockZ = chunkZ * CHUNK + localZ;
                for (int y = bottomY; y <= topY; y++) {
                    org.bukkit.block.data.BlockData designed = palette.designedAt(blockX, y, blockZ);
                    if (designed != null) {
                        if (designed.getMaterial() != Material.AIR) {
                            chunk.setBlock(localX, y, localZ, designed);
                        }
                        continue;
                    }
                    Material material = palette.materialAt(blockX, y, blockZ, false);
                    if (material != Material.AIR) {
                        chunk.setBlock(localX, y, localZ, material);
                    }
                }
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo world) {
        return biomes;
    }

    @Override
    public boolean shouldGenerateNoise() {
        return false;
    }

    @Override
    public boolean shouldGenerateSurface() {
        return true;
    }

    @Override
    public boolean shouldGenerateCaves() {
        return false;
    }

    @Override
    public boolean shouldGenerateDecorations() {
        return false;
    }

    @Override
    public boolean shouldGenerateMobs() {
        return false;
    }

    @Override
    public boolean shouldGenerateStructures() {
        return false;
    }

    @Override
    public int getBaseHeight(WorldInfo world, Random random, int x, int z, org.bukkit.HeightMap heightMap) {
        return palette.terrain().groundY() + 1;
    }
}
