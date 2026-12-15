package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface PlotWorlds {

    Optional<PlotWorldSpec> find(String world);

    List<PlotWorldSpec> all();

    default boolean isPlotWorld(String world) {
        return find(world).isPresent();
    }
}
