package com.uxplima.plots.domain.contest;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * How a contest decides who won.
 *
 * <p>Public, jury, or a mix, and the mix is the point: a purely public vote is won by whoever has the most
 * friends online, and a purely jury vote is a contest most of the server has no reason to walk round. Two
 * shares that add up to one let an operator say what their server actually is.
 *
 * <p>The dwell time is the contest's own, and it is longer than the everyday one for a reason: an everyday
 * rating is somebody saying they liked what they walked past, and a contest vote decides who gets paid.
 *
 * @param publicShare how much of the score the public vote is worth, from 0 to 1
 * @param juryShare how much the jury is worth, from 0 to 1
 * @param mustHaveStoodFor how long a voter has to have been inside an entry before they may judge it
 * @param juryPermission the node that makes somebody a judge, or blank for none
 * @param jury the judges named one by one, which may be empty
 * @param categories what a jury member scores, or empty for one number
 */
public record Judging(
        double publicShare,
        double juryShare,
        Duration mustHaveStoodFor,
        String juryPermission,
        Set<UUID> jury,
        List<String> categories) {

    /** How far off one the two shares may add up to before it is an operator's mistake rather than rounding. */
    private static final double SLACK = 0.0001d;

    public Judging {
        Objects.requireNonNull(mustHaveStoodFor, "mustHaveStoodFor");
        Objects.requireNonNull(juryPermission, "juryPermission");
        Objects.requireNonNull(jury, "jury");
        Objects.requireNonNull(categories, "categories");
        jury = Set.copyOf(jury);
        categories = List.copyOf(categories);
        if (publicShare < 0.0d || juryShare < 0.0d) {
            throw new IllegalArgumentException("a share of the score cannot be negative");
        }
        if (Math.abs(publicShare + juryShare - 1.0d) > SLACK) {
            throw new IllegalArgumentException(
                    "the public and jury shares have to add up to 1, got " + (publicShare + juryShare));
        }
        if (mustHaveStoodFor.isNegative()) {
            throw new IllegalArgumentException("a dwell time cannot be " + mustHaveStoodFor);
        }
    }

    /** Whether anybody who is not a judge may vote at all. */
    public boolean publicVotes() {
        return publicShare > 0.0d;
    }

    /** Whether a jury decides any of it. */
    public boolean juryVotes() {
        return juryShare > 0.0d;
    }

    /**
     * Whether a jury is named at all.
     *
     * <p>A contest whose jury is worth half the score and names nobody is an operator's mistake that would
     * otherwise show up as every entry scoring half of what it should.
     */
    public boolean namesAJury() {
        return !juryPermission.isBlank() || !jury.isEmpty();
    }

    /** Whether {@code player} is on the named list. A node is the caller's question, not this one's. */
    public boolean isNamed(UUID player) {
        Objects.requireNonNull(player, "player");
        return jury.contains(player);
    }

    /**
     * One score out of the two, weighted.
     *
     * <p>Both are on the same scale, so a mix of them is too. A contest with no jury weighs the public at
     * one and the jury at nothing, and the arithmetic below is the same in every case, which is why there
     * is no branch for it.
     */
    public double scoreOf(double publicAverage, double juryAverage) {
        return publicAverage * publicShare + juryAverage * juryShare;
    }
}
