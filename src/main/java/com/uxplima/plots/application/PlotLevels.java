package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import com.uxplima.plots.application.port.ContestResultRepository;
import com.uxplima.plots.application.port.RatingRepository;
import com.uxplima.plots.application.port.TipRepository;
import com.uxplima.plots.application.port.VisitRepository;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestResult;
import com.uxplima.plots.domain.level.LevelCurve;
import com.uxplima.plots.domain.level.LevelWeights;
import com.uxplima.plots.domain.level.PlotLevel;
import org.jspecify.annotations.NullMarked;

/**
 * How far a plot has climbed.
 *
 * <p>Worked out from what the plot has earned rather than stored. Everything it counts is already in
 * memory: the ratings, the visits, the tips and the results are all held, so a level is four map reads and
 * some arithmetic, and there is no sweep anywhere that has to keep a column right.
 *
 * <p>Nothing an owner does earns a point. A vote, a visit, a tip and a place in a contest are all somebody
 * else deciding the build was worth something, and a level that could be farmed by its owner would say
 * nothing about the build.
 *
 * <p>Tips are counted per whole unit and never converted: a plot tipped ten diamonds and one tipped ten
 * coins have both earned ten. That is the one place this plugin treats two currencies as comparable, and
 * it is comparing how often somebody thought a build was worth paying for rather than how much.
 */
@NullMarked
public final class PlotLevels {

    private final RatingRepository ratings;
    private final VisitRepository visits;
    private final TipRepository tips;
    private final ContestResultRepository results;
    private final Supplier<LevelCurve> curve;
    private final Supplier<LevelWeights> weights;

    public PlotLevels(
            RatingRepository ratings,
            VisitRepository visits,
            TipRepository tips,
            ContestResultRepository results,
            Supplier<LevelCurve> curve,
            Supplier<LevelWeights> weights) {
        this.ratings = Objects.requireNonNull(ratings, "ratings");
        this.visits = Objects.requireNonNull(visits, "visits");
        this.tips = Objects.requireNonNull(tips, "tips");
        this.results = Objects.requireNonNull(results, "results");
        this.curve = Objects.requireNonNull(curve, "curve");
        this.weights = Objects.requireNonNull(weights, "weights");
    }

    /** Where this plot has got to. */
    public PlotLevel of(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return PlotLevel.of(pointsOf(plot), curve.get());
    }

    /** What this plot has earned altogether, which is what a progress line reads. */
    public long pointsOf(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return weights.get().pointsFor(ratings.of(plot).size(), visits.visitorsOf(plot), tipped(plot), placesOf(plot));
    }

    /**
     * How many whole units this plot has been tipped, across every currency.
     *
     * <p>Added rather than converted, and the difference matters. Nothing here claims a diamond is worth a
     * coin: it counts how many times somebody thought the build was worth paying for, which is the thing a
     * level is about.
     */
    private long tipped(PlotId plot) {
        long total = 0L;
        for (Money amount : tips.of(plot)) {
            total += amount.amount().longValue();
        }
        return total;
    }

    /** Every place this plot has taken in a contest, which is the honour it earned rather than wears. */
    private List<Integer> placesOf(PlotId plot) {
        // Every place, not just the best one. A plot that came third three times has earned three thirds,
        // and a level that counted only the best would make the second contest worthless to enter.
        List<Integer> places = new ArrayList<>();
        for (ContestResult result : results.placesOf(plot)) {
            places.add(result.place());
        }
        return places;
    }
}
