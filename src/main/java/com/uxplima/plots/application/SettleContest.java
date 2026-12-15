package com.uxplima.plots.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.application.port.ContestResultRepository;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestResult;
import com.uxplima.plots.domain.contest.ContestSpec;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class SettleContest {

    @NullMarked
    public sealed interface Outcome {

        record Settled(List<ContestResult> places) implements Outcome {}

        record NotClosed(ContestPhase phase) implements Outcome {}

        record AlreadySettled() implements Outcome {}

        record NoEntries() implements Outcome {}
    }

    private final JudgeEntry judging;
    private final ContestResultRepository results;
    private final Clock clock;

    public SettleContest(JudgeEntry judging, ContestResultRepository results, Clock clock) {
        this.judging = Objects.requireNonNull(judging, "judging");
        this.results = Objects.requireNonNull(results, "results");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Outcome run(ContestSpec contest) {
        Objects.requireNonNull(contest, "contest");

        Instant now = clock.instant();
        ContestPhase phase = contest.phaseAt(now);
        if (phase != ContestPhase.CLOSED) {
            return new Outcome.NotClosed(phase);
        }
        if (results.settled(contest.id(), contest.runStartedAt(now))) {
            return new Outcome.AlreadySettled();
        }
        List<JudgeEntry.Scored> standing = judging.standing(contest);
        if (standing.isEmpty()) {
            return new Outcome.NoEntries();
        }
        List<ContestResult> places = new ArrayList<>();
        int place = 1;
        for (JudgeEntry.Scored scored : standing) {
            places.add(ContestResult.of(
                    contest.id(),
                    place++,
                    scored.entry(),
                    scored.score().rankedBy(contest.judging()),
                    scored.score().votes(),
                    now));
        }
        results.save(places);
        return new Outcome.Settled(places);
    }

    public List<ContestResult> resultOf(String contest) {
        Objects.requireNonNull(contest, "contest");
        return results.of(contest);
    }

    public Optional<ContestResult> honourOf(com.uxplima.plots.domain.PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return results.honourOf(plot);
    }
}
