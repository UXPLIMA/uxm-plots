package com.uxplima.plots.domain.contest;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Stars;

public record ContestVote(
        String contest, PlotId plot, UUID voter, Map<String, Stars> scores, Instant when, boolean jury) {

    public static final String OVERALL = "overall";

    public ContestVote {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(voter, "voter");
        Objects.requireNonNull(scores, "scores");
        Objects.requireNonNull(when, "when");
        if (scores.isEmpty()) {
            throw new IllegalArgumentException("a vote that scores nothing is not a vote");
        }
        scores = Map.copyOf(scores);
    }

    public static ContestVote of(String contest, PlotId plot, UUID voter, Stars stars, Instant when, boolean jury) {
        Objects.requireNonNull(stars, "stars");
        return new ContestVote(contest, plot, voter, Map.of(OVERALL, stars), when, jury);
    }

    public double average() {
        int total = 0;
        for (Stars stars : scores.values()) {
            total += stars.value();
        }
        return (double) total / scores.size();
    }
}
