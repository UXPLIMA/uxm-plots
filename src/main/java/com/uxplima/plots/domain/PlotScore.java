package com.uxplima.plots.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

/**
 * What a plot's ratings add up to.
 *
 * <p>Three numbers rather than one, and each of them answers a different question. The average is how good
 * people think it is. The count is how much that average is worth: a single five is not a rank, and every
 * product in this market lets one friend put a plot on top by saying so. The trending score is how much
 * anybody has thought about it lately, which is the only one that lets a plot built this week be found at
 * all.
 *
 * <p>Trending is the sum of each vote's weight, halving with age. A plot that was loved a year ago and
 * forgotten scores near nothing; a plot that five people rated yesterday scores more than one that fifty
 * rated two years ago. That is the point: the front page is for what is happening.
 *
 * @param votes how many people have said something
 * @param total the sum of what they said, so the average never drifts through repeated rounding
 * @param trending the decayed weight of those votes
 * @param byCategory what each part of a vote averages, when the operator asks for parts, with a part
 *     nobody has scored simply absent
 */
@NullMarked
public record PlotScore(int votes, double total, double trending, Map<String, Double> byCategory) {

    /** A plot nobody has rated. */
    public static final PlotScore NONE = new PlotScore(0, 0.0d, 0.0d, Map.of());

    public PlotScore {
        Objects.requireNonNull(byCategory, "byCategory");
        // The order an operator wrote their parts in is the order every window draws them in, and
        // Map.copyOf makes no promise about the order it hands its entries back.
        byCategory = Collections.unmodifiableMap(new LinkedHashMap<>(byCategory));
        if (votes < 0) {
            throw new IllegalArgumentException("a plot cannot have " + votes + " votes");
        }
        if (votes == 0 && total != 0.0d) {
            throw new IllegalArgumentException("no votes cannot add up to " + total);
        }
    }

    /** A score with no parts, which is what a server that names no categories has. */
    public static PlotScore of(int votes, double total, double trending) {
        return new PlotScore(votes, total, trending, Map.of());
    }

    /** The average, or zero when nobody has voted. Zero is outside the one to five range on purpose. */
    public double average() {
        return votes == 0 ? 0.0d : total / votes;
    }

    /** Whether anybody has said anything, which decides whether an average is worth drawing. */
    public boolean rated() {
        return votes > 0;
    }

    /**
     * The average, pulled towards {@code prior} until enough people have voted.
     *
     * <p>This is what a ranking sorts on, and the plain average is not. One friend saying five puts a plot
     * above every build on the server, and every product in this market ranks that way: the top of the
     * list is whoever asked a friend most recently. Weighting the average by how many people said it means
     * a plot has to earn its place, and it costs nothing at the top, where the vote count is large enough
     * that the prior has no say left.
     *
     * <p>Both numbers are the operator's. How many votes it takes to be believed and what an unrated plot
     * is assumed to be worth are a judgement about a server's own traffic, not a constant.
     *
     * @param confidenceVotes how many votes it takes before the plot's own average carries most of the weight
     * @param prior what a plot with nothing said about it counts as
     */
    public double weightedAverage(int confidenceVotes, double prior) {
        if (confidenceVotes < 0) {
            throw new IllegalArgumentException("a confidence cannot be " + confidenceVotes + " votes");
        }
        if (votes == 0 && confidenceVotes == 0) {
            // Nothing said and nothing assumed. Zero rather than a division by nothing, and zero is
            // outside the one to five range on purpose: it reads as unrated wherever it is drawn.
            return 0.0d;
        }
        return (total + confidenceVotes * prior) / (votes + (double) confidenceVotes);
    }

    /**
     * Work out the score of a set of ratings and visits as of {@code now}.
     *
     * <p>Requirement thirty eight asks for two things to decay and only one of them used to: a recent vote
     * and <b>a recent visit</b> weigh more than an old one, so a new build can reach the front page. A new
     * build has no votes. Visits are the only signal it has in its first hour, and trending built from
     * votes alone was a front page that could only be reached by builds that were already being seen.
     *
     * @param seen when each visitor was last on the plot, one instant per visitor
     * @param halfLife how long it takes a vote or a visit to count half as much towards trending
     * @param visitWeight what one fresh visit is worth beside one star of one fresh vote. The operator's,
     *     because a server where building is the point and one where visiting is the point want different
     *     numbers, and neither of them is ours to choose
     */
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
        // Each part's own running total and its own count. Dividing a part by the number of votes on the
        // plot rather than by the number on that part would read every unscored part as a zero, and a
        // plot whose operator added a fourth category yesterday would drop a star overnight.
        Map<String, Double> partTotals = new LinkedHashMap<>();
        Map<String, Integer> partVotes = new LinkedHashMap<>();
        for (Rating rating : ratings) {
            // One vote, however many parts it has. Counting the parts instead is how one person comes to
            // count three times, and it is the thing every product in this market does wrong.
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
            // The same curve as a vote, so one number decides how fast the front page forgets. Two would
            // be two settings an operator has to keep in step, and the one they forget is this one.
            double ageSeconds =
                    Math.max(0.0d, (double) Duration.between(when, now).toSeconds());
            trending += visitWeight * Math.pow(0.5d, ageSeconds / halfLifeSeconds);
        }
        Map<String, Double> byCategory = new LinkedHashMap<>();
        partTotals.forEach((part, sum) -> byCategory.put(part, sum / partVotes.getOrDefault(part, 1)));
        return new PlotScore(votes, total, trending, byCategory);
    }
}
