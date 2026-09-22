package com.uxplima.plots.application.port;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Who has been to a plot.
 *
 * <p>One row per player per plot, so the headline number is how many different people have seen it rather
 * than how many times a door has opened. A raw count of entries is farmed by walking in and out of your own
 * build, and every product in this market that shows one is showing that.
 */
@NullMarked
public interface VisitRepository {

    /** Note that {@code visitor} was at {@code plot}. A second visit updates the time and the count. */
    void record(PlotId plot, UUID visitor, Instant when);

    /**
     * When each visitor was last on this plot, one instant per visitor.
     *
     * <p>For the trending score, which decays a visit the way it decays a vote. Only the last visit of
     * each player is kept, which is also all that should count: a player who walks in and out twenty
     * times has not made a build twenty times as interesting.
     */
    java.util.List<java.time.Instant> lastVisitsTo(PlotId plot);

    /** How many different people have been to this plot. */
    int visitorsOf(PlotId plot);

    /** When this player was last there, when they ever were. */
    Optional<Instant> lastVisit(PlotId plot, UUID visitor);

    /** Take every visit to a plot away, which abandoning one does. */
    void forget(PlotId plot);
}
