package com.uxplima.plots.adapter.inbound;

import java.util.Map;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Standing {

    long secondsIn(UUID player, PlotId plot);

    Map<UUID, PlotId> everyone();

    java.util.Optional<PlotId> at(UUID player);
}
