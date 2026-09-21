package com.uxplima.plots.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

import com.uxplima.plots.application.port.ContestVoteRepository;
import com.uxplima.plots.domain.contest.ContestVote;
import org.jspecify.annotations.NullMarked;

/**
 * Paying somebody for looking at a build and saying what they thought.
 *
 * <p>A contest whose entries nobody visits is a contest decided by three votes, so the reward exists to
 * get people walking round the entries. The cap exists because without it the reward is a farm: a player
 * who can be paid for a hundred votes an hour will cast a hundred votes an hour and look at none of them.
 *
 * <p>How many somebody has been paid for today is not stored. It is counted off the votes they have cast,
 * because the votes already carry the moment they were cast and a second store of the same fact is the one
 * that goes wrong: it survives a restart or it does not, it agrees with the votes or it drifts, and
 * whichever way it breaks it breaks silently.
 *
 * <p>Changing an old vote re-stamps it, so a change counts against today's cap. That is the conservative
 * direction on purpose: it can bring somebody to the cap sooner, and it can never pay them twice, because
 * only a vote that was not there before is paid at all.
 */
@NullMarked
public final class VoteRewards {

    /**
     * What the operator decided.
     *
     * @param perDay how many votes a day are paid for. A day is the operator's day, not the server's
     *     uptime, because a player counts in days and an uptime counter resets whenever the host reboots.
     * @param day which day that is, since a server and its players are often in different places
     */
    public record Rules(int perDay, ZoneId day) {

        public Rules {
            Objects.requireNonNull(day, "day");
            if (perDay < 0) {
                throw new IllegalArgumentException("a cap of " + perDay + " votes a day is not a number of votes");
            }
        }

        /** Whether anybody is paid for voting at all. */
        public boolean payAnybody() {
            return perDay > 0;
        }
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** They have earned it, and this is how many of today's they have used. */
        record Earned(int today, int perDay) implements Outcome {}

        /** They are past the cap, so nothing is paid and they are told when it comes back. */
        record Capped(int perDay) implements Outcome {}

        /** The operator pays nobody for voting. */
        record Off() implements Outcome {}
    }

    private final ContestVoteRepository votes;
    private final Supplier<Rules> rules;
    private final Clock clock;

    public VoteRewards(ContestVoteRepository votes, Supplier<Rules> rules, Clock clock) {
        this.votes = Objects.requireNonNull(votes, "votes");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Whether this voter has earned something for the vote they have just cast.
     *
     * <p>Asked after the vote is written, so the vote being asked about is one of the ones counted. A
     * caller that asked first would pay the cap plus one.
     */
    public Outcome earn(UUID voter) {
        Objects.requireNonNull(voter, "voter");

        Rules how = rules.get();
        if (!how.payAnybody()) {
            return new Outcome.Off();
        }
        int today = castToday(voter, how.day());
        return today > how.perDay() ? new Outcome.Capped(how.perDay()) : new Outcome.Earned(today, how.perDay());
    }

    /** How many votes this person has cast today, counted off the votes themselves. */
    private int castToday(UUID voter, ZoneId day) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), day);
        List<ContestVote> cast = votes.castBy(voter);
        int counted = 0;
        for (ContestVote vote : cast) {
            if (LocalDate.ofInstant(vote.when(), day).equals(today)) {
                counted++;
            }
        }
        return counted;
    }
}
