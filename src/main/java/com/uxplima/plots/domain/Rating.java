package com.uxplima.plots.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.NullMarked;

/**
 * One player's opinion of one plot.
 *
 * <p>One per player per plot, which is the whole of what makes an average mean anything. Every product in
 * this market stores a rating and none of them stops the same person voting twice from two accounts; this
 * one cannot stop the accounts, but it can make sure that one account is one vote and that the vote came
 * from somebody who actually stood in the build.
 *
 * @param plot which plot
 * @param voter who said it
 * @param stars what they said
 * @param when they said it, which the trending score reads
 */
@NullMarked
public record Rating(PlotId plot, UUID voter, Stars stars, Instant when) {

    public Rating {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(voter, "voter");
        Objects.requireNonNull(stars, "stars");
        Objects.requireNonNull(when, "when");
    }
}
