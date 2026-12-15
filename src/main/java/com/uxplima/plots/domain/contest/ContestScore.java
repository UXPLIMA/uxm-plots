package com.uxplima.plots.domain.contest;

import java.util.Collection;
import java.util.Objects;

public record ContestScore(int publicVotes, double publicTotal, int juryVotes, double juryTotal) {

    public static final ContestScore NONE = new ContestScore(0, 0.0d, 0, 0.0d);

    public ContestScore {
        if (publicVotes < 0 || juryVotes < 0) {
            throw new IllegalArgumentException("an entry cannot have a negative number of votes");
        }
    }

    public double publicAverage() {
        return publicVotes == 0 ? 0.0d : publicTotal / publicVotes;
    }

    public double juryAverage() {
        return juryVotes == 0 ? 0.0d : juryTotal / juryVotes;
    }

    public int votes() {
        return publicVotes + juryVotes;
    }

    public boolean judged() {
        return votes() > 0;
    }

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
