package com.uxplima.plots.application;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.RatingRepository;
import com.uxplima.plots.application.port.VisitRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Rating;

/**
 * The two stores that only have to answer one question here: were you told to forget?
 *
 * <p>Abandoning a plot has to reach every store that knows about it, or the next player to claim that
 * square inherits somebody else's rating and somebody else's visit count. These two record the call and
 * nothing else, because that is the whole of what the use case owes them.
 */
final class FakeForgetting implements RatingRepository, VisitRepository {

    /** Which plots were told to forget, which is what the test reads. */
    final List<PlotId> forgotten = new ArrayList<>();

    @Override
    public Optional<Rating> find(PlotId plot, UUID voter) {
        return Optional.empty();
    }

    @Override
    public List<Rating> of(PlotId plot) {
        return List.of();
    }

    @Override
    public void save(Rating rating) {
        throw new UnsupportedOperationException("nothing here writes a rating");
    }

    @Override
    public void record(PlotId plot, UUID visitor, Instant when) {
        throw new UnsupportedOperationException("nothing here writes a visit");
    }

    @Override
    public java.util.List<java.time.Instant> lastVisitsTo(PlotId plot) {

        return java.util.List.of();
    }

    @Override
    public int visitorsOf(PlotId plot) {
        return 0;
    }

    @Override
    public Optional<Instant> lastVisit(PlotId plot, UUID visitor) {
        return Optional.empty();
    }

    @Override
    public void forget(PlotId plot) {
        forgotten.add(plot);
    }
}
