package com.uxplima.plots.application.port;

import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.across.Handoff;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface AcrossServers {

    void hereIAm(String server, java.util.Collection<String> worlds);

    Optional<String> whoHas(String world);

    void onTheirWay(Handoff handoff);

    Optional<Handoff> arriving(UUID player);

    int worldsKnown();

    default Optional<String> whoHas(PlotId plot) {
        return whoHas(plot.world());
    }
}
