package com.uxplima.plots.adapter.outbound.world;

import java.util.List;
import java.util.Objects;

import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;

public final class SingleBiomeProvider extends BiomeProvider {

    private final Biome biome;

    private SingleBiomeProvider(Biome biome) {
        this.biome = biome;
    }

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
