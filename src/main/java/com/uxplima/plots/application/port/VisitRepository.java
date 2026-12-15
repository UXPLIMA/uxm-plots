package com.uxplima.plots.application.port;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface VisitRepository {

    void record(PlotId plot, UUID visitor, Instant when);

    java.util.List<java.time.Instant> lastVisitsTo(PlotId plot);

    int visitorsOf(PlotId plot);

    Optional<Instant> lastVisit(PlotId plot, UUID visitor);

    void forget(PlotId plot);
}
