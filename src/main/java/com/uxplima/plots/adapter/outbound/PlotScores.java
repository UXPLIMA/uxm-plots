package com.uxplima.plots.adapter.outbound;

import java.time.Clock;
import java.util.Objects;
import java.util.function.Supplier;

import com.uxplima.plots.application.port.RatingRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotScore;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotScores {

    private final RatingRepository ratings;

    private final com.uxplima.plots.application.port.VisitRepository visits;

    private final Supplier<PluginSettings.RatingRules> rules;
    private final Clock clock;

    public PlotScores(
            RatingRepository ratings,
            Supplier<PluginSettings.RatingRules> rules,
            Clock clock,
            com.uxplima.plots.application.port.VisitRepository visits) {
        this.ratings = Objects.requireNonNull(ratings, "ratings");
        this.visits = Objects.requireNonNull(visits, "visits");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public PlotScore of(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return PlotScore.of(
                ratings.of(plot),
                visits.lastVisitsTo(plot),
                clock.instant(),
                rules.get().trendingHalfLife(),
                rules.get().trendingVisitWeight());
    }
}
