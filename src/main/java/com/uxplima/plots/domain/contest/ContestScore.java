package com.uxplima.plots.domain.contest;

import java.util.Collection;
import java.util.Objects;

/**
 * What an entry's votes add up to.
 *
 * <p>Worked out from the votes every time anybody asks and never stored, for the reason a phase is never
 * stored: a score in a column is wrong the moment somebody changes their vote, and fixing it needs a
 * recompute routine that runs on the morning it is needed and has therefore never been tested.
 *
 * <p>The public and the jury are counted apart and mixed by the contest's own weights. A contest with no
 * jury weighs the public at one and the jury at nothing, and the arithmetic is the same in every case.
 *
 * @param publicVotes how many people voted
 * @param publicTotal what they said, added up
 * @param juryVotes how many judges scored it
 * @param juryTotal what they said, added up
 */
public record ContestScore(int publicVotes, double publicTotal, int juryVotes, double juryTotal) {

    /** An entry nobody has judged. */
    public static final ContestScore NONE = new ContestScore(0, 0.0d, 0, 0.0d);

    public ContestScore {
        if (publicVotes < 0 || juryVotes < 0) {
            throw new IllegalArgumentException("an entry cannot have a negative number of votes");
        }
    }

    /** The public's average, or zero when nobody voted. Zero is outside the one to five range on purpose. */
    public double publicAverage() {
        return publicVotes == 0 ? 0.0d : publicTotal / publicVotes;
    }

    /** The jury's average, or zero when nobody judged it. */
    public double juryAverage() {
        return juryVotes == 0 ? 0.0d : juryTotal / juryVotes;
    }

    /** How many opinions there are altogether, which is what decides whether a score is worth drawing. */
    public int votes() {
        return publicVotes + juryVotes;
    }

    public boolean judged() {
        return votes() > 0;
    }

    /**
     * The one number this entry is ranked by.
     *
     * <p>A side that nobody voted on is dropped rather than counted as zero, and its share goes to the
     * other. A contest whose jury has not finished would otherwise show every entry at half its score, and
     * an entry the jury reached would beat one it had not for no reason anybody could read.
     */
    public double rankedBy(Judging judging) {
        Objects.requireNonNull(judging, "judging");
        boolean hasPublic = publicVotes > 0 && judging.publicVotes();
        boolean hasJury = juryVotes > 0 && judging.juryVotes();
        if (hasPublic && hasJury) {
            return judging.scoreOf(publicAverage(), juryAverage());
        }
        if (hasPublic) {
            return publicAverage();
        }
        return hasJury ? juryAverage() : 0.0d;
    }

    /** Add up a set of votes, keeping the two sides apart. */
    public static ContestScore of(Collection<ContestVote> votes) {
        Objects.requireNonNull(votes, "votes");
        int publicVotes = 0;
        double publicTotal = 0.0d;
        int juryVotes = 0;
        double juryTotal = 0.0d;
        for (ContestVote vote : votes) {
            if (vote.jury()) {
                juryVotes++;
                juryTotal += vote.average();
            } else {
                publicVotes++;
                publicTotal += vote.average();
            }
        }
        return new ContestScore(publicVotes, publicTotal, juryVotes, juryTotal);
    }
}
