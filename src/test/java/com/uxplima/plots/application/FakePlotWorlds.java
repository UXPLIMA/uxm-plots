package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotGrid;
import com.uxplima.plots.domain.world.PlotWalls;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.WorldLayer;
import com.uxplima.plots.domain.world.WorldLayers;

/** The worlds a test says exist, with a shape nothing above the generator reads. */
final class FakePlotWorlds implements PlotWorlds {

    private final List<PlotWorldSpec> worlds = new ArrayList<>();

    FakePlotWorlds(String... names) {
        for (String name : names) {
            worlds.add(new PlotWorldSpec(
                    name,
                    PlotGrid.of(32, 4),
                    new WorldLayers(-64, List.of(new WorldLayer("BEDROCK", 1), new WorldLayer("GRASS_BLOCK", 1))),
                    new PlotWalls("SMOOTH_STONE", "STONE_SLAB", "BRICK_SLAB"),
                    "SMOOTH_STONE_SLAB",
                    "PLAINS",
                    0,
                    java.util.Map.of(),
                    java.util.Set.of()));
        }
    }

    @Override
    public Optional<PlotWorldSpec> find(String world) {
        return worlds.stream().filter(spec -> spec.world().equals(world)).findFirst();
    }

    @Override
    public List<PlotWorldSpec> all() {
        return List.copyOf(worlds);
    }
}
