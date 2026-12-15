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

    public PlotLevel of(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return PlotLevel.of(pointsOf(plot), curve.get());
    }

    public long pointsOf(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return weights.get().pointsFor(ratings.of(plot).size(), visits.visitorsOf(plot), tipped(plot), placesOf(plot));
    }

    private long tipped(PlotId plot) {
        long total = 0L;
        for (Money amount : tips.of(plot)) {
            total += amount.amount().longValue();
        }
        return total;
    }

    private List<Integer> placesOf(PlotId plot) {
        List<Integer> places = new ArrayList<>();
        for (ContestResult result : results.placesOf(plot)) {
            places.add(result.place());
        }
        return places;
    }
}
