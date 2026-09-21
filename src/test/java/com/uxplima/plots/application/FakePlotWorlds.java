package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;

/** The worlds a test says exist, with a shape nothing above the generator reads. */
final class FakePlotWorlds implements PlotWorlds {

    private final List<PlotWorldSpec> worlds = new ArrayList<>();

    FakePlotWorlds(String... names) {
        for (String name : names) {
            worlds.add(Worlds.of(name));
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
