package com.uxplima.plots.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record PlotScore(int votes, double total, double trending, Map<String, Double> byCategory) {

    public static final PlotScore NONE = new PlotScore(0, 0.0d, 0.0d, Map.of());

    public PlotScore {
        Objects.requireNonNull(byCategory, "byCategory");
        byCategory = Collections.unmodifiableMap(new LinkedHashMap<>(byCategory));
        if (votes < 0) {
            throw new IllegalArgumentException("a plot cannot have " + votes + " votes");
        }
        if (votes == 0 && total != 0.0d) {
            throw new IllegalArgumentException("no votes cannot add up to " + total);
        }
    }

    public static PlotScore of(int votes, double total, double trending) {
        return new PlotScore(votes, total, trending, Map.of());
    }

    public double average() {
        return votes == 0 ? 0.0d : total / votes;
    }

    public boolean rated() {
        return votes > 0;
    }

    public double weightedAverage(int confidenceVotes, double prior) {
        if (confidenceVotes < 0) {
            throw new IllegalArgumentException("a confidence cannot be " + confidenceVotes + " votes");
        }
        if (votes == 0 && confidenceVotes == 0) {
            return 0.0d;
        }
        return (total + confidenceVotes * prior) / (votes + (double) confidenceVotes);
    }

    public static PlotScore of(
            Collection<Rating> ratings, Collection<Instant> seen, Instant now, Duration halfLife, double visitWeight) {
        Objects.requireNonNull(ratings, "ratings");
        Objects.requireNonNull(seen, "seen");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(halfLife, "halfLife");
        if (visitWeight < 0.0d) {
            throw new IllegalArgumentException("a visit cannot be worth less than nothing, got " + visitWeight);
        }
        if (halfLife.isZero() || halfLife.isNegative()) {
            throw new IllegalArgumentException("a half life has to be a length of time, got " + halfLife);
        }
        int votes = 0;
        double total = 0.0d;
        double trending = 0.0d;
        double halfLifeSeconds = (double) halfLife.toSeconds();
        Map<String, Double> partTotals = new LinkedHashMap<>();
        Map<String, Integer> partVotes = new LinkedHashMap<>();
        for (Rating rating : ratings) {
            votes++;
            total += rating.score();
            double ageSeconds =
                    Math.max(0.0d, (double) Duration.between(rating.when(), now).toSeconds());
            trending += rating.score() * Math.pow(0.5d, ageSeconds / halfLifeSeconds);
            rating.byCategory().forEach((part, given) -> {
                partTotals.merge(part, (double) given.value(), Double::sum);
                partVotes.merge(part, 1, Integer::sum);
            });
        }
        for (Instant when : seen) {
            double ageSeconds =
                    Math.max(0.0d, (double) Duration.between(when, now).toSeconds());
            trending += visitWeight * Math.pow(0.5d, ageSeconds / halfLifeSeconds);
        }
        Map<String, Double> byCategory = new LinkedHashMap<>();
        partTotals.forEach((part, sum) -> byCategory.put(part, sum / partVotes.getOrDefault(part, 1)));
        return new PlotScore(votes, total, trending, byCategory);
    }
}
