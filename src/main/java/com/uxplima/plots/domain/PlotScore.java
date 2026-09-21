package com.uxplima.plots.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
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
 */
@NullMarked
public record PlotScore(int votes, long total, double trending) {

    /** A plot nobody has rated. */
    public static final PlotScore NONE = new PlotScore(0, 0L, 0.0d);

    public PlotScore {
        if (votes < 0) {
            throw new IllegalArgumentException("a plot cannot have " + votes + " votes");
        }
        if (votes == 0 && total != 0) {
            throw new IllegalArgumentException("no votes cannot add up to " + total);
        }
    }

    /** The average, or zero when nobody has voted. Zero is outside the one to five range on purpose. */
    public double average() {
        return votes == 0 ? 0.0d : (double) total / votes;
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
     * Work out the score of a set of ratings as of {@code now}.
     *
     * @param halfLife how long it takes a vote to count half as much towards trending
     */
    public static PlotScore of(Collection<Rating> ratings, Instant now, Duration halfLife) {
        Objects.requireNonNull(ratings, "ratings");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(halfLife, "halfLife");
        if (halfLife.isZero() || halfLife.isNegative()) {
            throw new IllegalArgumentException("a half life has to be a length of time, got " + halfLife);
        }
        int votes = 0;
        long total = 0;
        double trending = 0.0d;
        double halfLifeSeconds = (double) halfLife.toSeconds();
        for (Rating rating : ratings) {
            votes++;
            total += rating.stars().value();
            double ageSeconds =
                    Math.max(0.0d, (double) Duration.between(rating.when(), now).toSeconds());
            trending += rating.stars().value() * Math.pow(0.5d, ageSeconds / halfLifeSeconds);
        }
        return new PlotScore(votes, total, trending);
    }
}
