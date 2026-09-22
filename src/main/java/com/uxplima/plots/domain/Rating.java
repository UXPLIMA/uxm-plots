package com.uxplima.plots.domain;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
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
 * <p><b>Categories do not turn one vote into several.</b> An operator who asks for build, detail and theme
 * has asked for one opinion in three parts, and the part that is easy to get wrong is exactly this: three
 * rows, three stars, three contributions to the average, and one person counting three times. What this
 * vote is worth to an average is {@link #score}, which is one number however many parts it has.
 *
 * <p>{@link #stars} is that same opinion as a whole number, for the windows that draw a row of five stars
 * and cannot draw four and a third of them. It is rounded once, here, rather than in every window that
 * needs it, and the record refuses to hold one that disagrees with the parts.
 *
 * @param plot which plot
 * @param voter who said it
 * @param stars what they said overall, as a whole number
 * @param byCategory what they said part by part, empty when the operator named no categories
 * @param when they said it, which the trending score reads
 */
@NullMarked
public record Rating(PlotId plot, UUID voter, Stars stars, Map<String, Stars> byCategory, Instant when) {

    public Rating {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(voter, "voter");
        Objects.requireNonNull(stars, "stars");
        Objects.requireNonNull(when, "when");
        Objects.requireNonNull(byCategory, "byCategory");
        // The order an operator wrote their categories in is the order every window draws them in, and
        // Map.copyOf makes no promise about the order it hands its entries back.
        byCategory = Collections.unmodifiableMap(new LinkedHashMap<>(byCategory));
        if (!byCategory.isEmpty() && !stars.equals(roundedMean(byCategory))) {
            throw new IllegalArgumentException("a vote of " + stars.value() + " overall does not agree with"
                    + " what it says part by part, which would put one number in the gallery and another"
                    + " on the plot");
        }
    }

    /** A vote on a server that names no categories, which is every server until an operator names one. */
    public static Rating plain(PlotId plot, UUID voter, Stars stars, Instant when) {
        return new Rating(plot, voter, stars, Map.of(), when);
    }

    /** A vote scored part by part. The whole number is worked out from the parts and never passed in. */
    public static Rating scored(PlotId plot, UUID voter, Map<String, Stars> byCategory, Instant when) {
        Objects.requireNonNull(byCategory, "byCategory");
        if (byCategory.isEmpty()) {
            throw new IllegalArgumentException("a vote scored part by part has to have a part");
        }
        return new Rating(plot, voter, roundedMean(byCategory), byCategory, when);
    }

    /**
     * What this vote is worth to an average.
     *
     * <p>One number however many parts it has, and the exact mean rather than the rounded one: a voter who
     * said five, four and four said four and a third, and rounding that to four before it reaches an
     * average throws away a third of a star on every vote in the same direction every time.
     */
    public double score() {
        if (byCategory.isEmpty()) {
            return stars.value();
        }
        double total = 0.0d;
        for (Stars given : byCategory.values()) {
            total += given.value();
        }
        return total / byCategory.size();
    }

    /** The same vote with one of its parts changed, or given for the first time. */
    public Rating scoring(String category, Stars given, Instant when) {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(given, "given");
        Map<String, Stars> parts = new LinkedHashMap<>(byCategory);
        parts.put(category, given);
        return scored(plot, voter, parts, when);
    }

    private static Stars roundedMean(Map<String, Stars> parts) {
        double total = 0.0d;
        for (Stars given : parts.values()) {
            total += given.value();
        }
        return Stars.parse((int) Math.round(total / parts.size()))
                .orElseThrow(() -> new IllegalArgumentException("a mean of stars is not a number of stars"));
    }
}
