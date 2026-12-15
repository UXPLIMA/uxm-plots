package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface PlotRepository {

    Optional<Plot> find(PlotId id);

    List<Plot> named(String name);

    List<Plot> all();

    List<Plot> ownedBy(UUID owner);

    int countIn(UUID owner, String world);

    int countEverywhere(UUID owner);

    void save(Plot plot);

    void delete(PlotId id);

    default <T> T locked(PlotId id, java.util.function.Supplier<T> work) {
        java.util.Objects.requireNonNull(id, "id");
        return work.get();
    }
}
