package com.uxplima.plots.adapter.outbound.world;

import java.util.Objects;
import java.util.Random;

import org.bukkit.Material;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import com.uxplima.plots.domain.world.PlotWorldSpec;

/**
 * Writes a plot world's chunks.
 *
 * <p>It decides nothing. Every block it writes comes out of {@link TerrainPalette}, which comes out of the
 * rules in the domain, so the world a player claims and the world a reset restores are the same world by
 * construction rather than by two pieces of code agreeing.
 *
 * <p>Everything vanilla would add is switched off: no noise, no caves, no structures, no decorations, no
 * mobs. A plot world is a grid and nothing else, and a cave under a plot is a hole in somebody's build.
 *
 * <p>It holds no mutable state and reads only arrays that were built before the world existed, so the server
 * may call it from as many threads as it likes. Chunk generation is the one place a server will happily use
 * every core it has, and a generator that has to be serialised turns a pre generation run from minutes into
 * hours.
 *
 * <p>Bedrock is in the layers rather than in an override. Paper deprecated the switch that asked vanilla not
 * to add its own, and the layers put the block where the operator wrote it either way.
 */
public final class PlotChunkGenerator extends ChunkGenerator {

    /** The width of a chunk, which is the range the generator is handed in one call. */
    private static final int CHUNK = 16;

    private final TerrainPalette palette;
    private final BiomeProvider biomes;

    public PlotChunkGenerator(TerrainPalette palette, BiomeProvider biomes) {
        this.palette = Objects.requireNonNull(palette, "palette");
        this.biomes = Objects.requireNonNull(biomes, "biomes");
    }

    /** The world this generator was built for, which is how a caller checks it has the right one. */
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
        // Ours, not vanilla's: generateSurface above is the whole world.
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
