package com.uxplima.plots.adapter.outbound;

import java.time.Clock;
import java.util.Objects;
import java.util.function.Supplier;

import com.uxplima.plots.application.port.RatingRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotScore;
import org.jspecify.annotations.NullMarked;

/**
 * What a plot's ratings add up to, worked out when somebody asks.
 *
 * <p>Worked out rather than stored, because the trending half of it changes every second whether anybody
 * votes or not: a stored number would be wrong the moment after it was written and would need a sweep over
 * every plot to fix. The ratings are in memory, so this is a walk over a handful of records.
 *
 * <p>The half life comes from the settings on every call rather than being captured, so an operator who
 * changes it and reloads sees the front page move without a restart.
 */
@NullMarked
public final class PlotScores {

    private final RatingRepository ratings;
    private final Supplier<PluginSettings.RatingRules> rules;
    private final Clock clock;

    public PlotScores(RatingRepository ratings, Supplier<PluginSettings.RatingRules> rules, Clock clock) {
        this.ratings = Objects.requireNonNull(ratings, "ratings");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** What people think of this plot, and how much anybody has thought about it lately. */
    public PlotScore of(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return PlotScore.of(ratings.of(plot), clock.instant(), rules.get().trendingHalfLife());
    }
}
