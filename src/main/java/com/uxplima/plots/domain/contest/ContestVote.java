package com.uxplima.plots.domain.contest;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Stars;

/**
 * One person's opinion of one entry.
 *
 * <p>Held as a score per category rather than a number, because a jury scores build, detail and theme
 * separately and the public scores one thing. One shape covers both: a public vote is a map with one
 * entry, under {@link #OVERALL}, and everything that reads a vote reads the same map either way.
 *
 * <p>A vote can be changed until judging closes. It is one row per voter per entry and a second vote
 * replaces the first, which is what makes an average mean anything and what lets a jury member think
 * again after walking round the last three.
 *
 * @param contest which contest
 * @param plot which entry
 * @param voter who said it
 * @param scores what they said, by category
 * @param when they last said it, which is what a change moves
 * @param jury whether this was cast as a judge rather than as a member of the public
 */
public record ContestVote(
        String contest, PlotId plot, UUID voter, Map<String, Stars> scores, Instant when, boolean jury) {

    /** What a vote with no categories is filed under. */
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

    /** One number from somebody who is not judging by category. */
    public static ContestVote of(String contest, PlotId plot, UUID voter, Stars stars, Instant when, boolean jury) {
        Objects.requireNonNull(stars, "stars");
        return new ContestVote(contest, plot, voter, Map.of(OVERALL, stars), when, jury);
    }

    /**
     * What this vote is worth, which is the mean of its categories.
     *
     * <p>The mean rather than the sum, so a jury scoring three categories and one scoring one are on the
     * same scale as each other and as the public. A contest that added them up would make its own jury
     * three times as loud by adding a category.
     */
    public double average() {
        int total = 0;
        for (Stars stars : scores.values()) {
            total += stars.value();
        }
        return (double) total / scores.size();
    }
}
