package com.uxplima.plots.adapter.outbound.world;

import java.util.List;
import java.util.Objects;

import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;

/**
 * One biome, everywhere in a plot world.
 *
 * <p>A plot world has no terrain to vary with, so a biome here is a colour and a weather rule rather than a
 * landscape. One value for the whole world is what an operator wants: a plot whose grass is a different
 * green from its neighbour's, because the biome map happened to change under it, reads as a bug in the
 * world and not as a feature of it.
 *
 * <p>A plot may still carry its own biome later, and that is a block level change on a claimed plot rather
 * than a question for the generator.
 */
public final class SingleBiomeProvider extends BiomeProvider {

    private final Biome biome;

    private SingleBiomeProvider(Biome biome) {
        this.biome = biome;
    }

    /**
     * The provider for a world that names {@code biome}.
     *
     * @throws IllegalArgumentException when the server has no biome by that name, naming it
     */
    public static SingleBiomeProvider of(String name) {
        Objects.requireNonNull(name, "name");
        Biome found = Biomes.named(name)
                .orElseThrow(() -> new IllegalArgumentException("this server has no biome called \"" + name + "\""));
        return new SingleBiomeProvider(found);
    }

    @Override
    public Biome getBiome(WorldInfo world, int x, int y, int z) {
        return biome;
    }

    @Override
    public List<Biome> getBiomes(WorldInfo world) {
        return List.of(biome);
    }
}
