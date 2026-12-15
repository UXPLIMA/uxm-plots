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

@NullMarked
public final class VoteRewards {

    public record Rules(int perDay, ZoneId day) {

        public Rules {
            Objects.requireNonNull(day, "day");
            if (perDay < 0) {
                throw new IllegalArgumentException("a cap of " + perDay + " votes a day is not a number of votes");
            }
        }

        public boolean payAnybody() {
            return perDay > 0;
        }
    }

    @NullMarked
    public sealed interface Outcome {

        record Earned(int today, int perDay) implements Outcome {}

        record Capped(int perDay) implements Outcome {}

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

    public Outcome earn(UUID voter) {
        Objects.requireNonNull(voter, "voter");

        Rules how = rules.get();
        if (!how.payAnybody()) {
            return new Outcome.Off();
        }
        int today = castToday(voter, how.day());
        return today > how.perDay() ? new Outcome.Capped(how.perDay()) : new Outcome.Earned(today, how.perDay());
    }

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
