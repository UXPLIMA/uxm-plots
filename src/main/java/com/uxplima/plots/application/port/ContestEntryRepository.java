package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestEntry;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface ContestEntryRepository {

    List<ContestEntry> of(String contest);

    Optional<ContestEntry> entryOf(String contest, UUID player);

    Optional<ContestEntry> entryOn(PlotId plot);

    void save(ContestEntry entry);

    void remove(String contest, PlotId plot);

    void forget(String contest);
}
