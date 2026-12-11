package com.uxplima.plots.adapter.outbound.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;

import com.uxplima.plots.domain.world.PlotTerrain;
import org.jspecify.annotations.NullMarked;

/**
 * The world's biome, except where its design gives a column one of its own.
 *
 * <p>A river between plots is water that looks like a river only in a river biome, and a design built in one
 * carries it. Every biome the design names is resolved here, once, so a design naming a biome this server
 * does not have is refused when the world is set up rather than painted as something else.
 */
@NullMarked
public final class DesignedBiomeProvider extends BiomeProvider {

    private final PlotTerrain terrain;
    private final Biome plain;
    private final Map<String, Biome> designed;

    private DesignedBiomeProvider(PlotTerrain terrain, Biome plain, Map<String, Biome> designed) {
        this.terrain = terrain;
        this.plain = plain;
        this.designed = designed;
    }

    /**
     * The biomes of a world.
     *
     * @throws IllegalArgumentException when the world or its design names a biome this server does not have
     */
    public static BiomeProvider of(PlotTerrain terrain) {
        Objects.requireNonNull(terrain, "terrain");
        String name = terrain.spec().biome();
        Biome plain = Biomes.named(name)
                .orElseThrow(() -> new IllegalArgumentException("this server has no biome called \"" + name + "\""));
        if (!terrain.spec().design().hasBiomes()) {
            return SingleBiomeProvider.of(name);
        }
        Map<String, Biome> designed = new HashMap<>();
        var design = terrain.spec().design();
        for (int column = 0; column < design.cellSize(); column++) {
            for (int row = 0; row < design.cellSize(); row++) {
                Optional<String> biome = design.biomeAt(column, row);
                if (biome.isPresent() && !designed.containsKey(biome.get())) {
                    String key = biome.get();
                    designed.put(
                            key,
                            Biomes.named(key)
                                    .orElseThrow(() -> new IllegalArgumentException(
                                            "its design names a biome this server does not have, \"" + key + "\"")));
                }
            }
        }
        return new DesignedBiomeProvider(terrain, plain, Map.copyOf(designed));
    }

    @Override
    public Biome getBiome(WorldInfo world, int x, int y, int z) {
        Optional<String> biome = terrain.designedBiomeAt(x, z);
        if (biome.isEmpty()) {
            return plain;
        }
        Biome found = designed.get(biome.get());
        return found == null ? plain : found;
    }

    @Override
    public List<Biome> getBiomes(WorldInfo world) {
        Set<Biome> every = new LinkedHashSet<>();
        every.add(plain);
        every.addAll(designed.values());
        return new ArrayList<>(every);
    }
}
