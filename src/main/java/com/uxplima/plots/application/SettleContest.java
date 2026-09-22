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

/**
 * Working out how a contest ended, once.
 *
 * <p>The once is the whole of it. A contest's phase is read off the clock and is therefore never an event
 * anybody can subscribe to: there is no moment when judging closes, only a moment after which it is closed.
 * So the question is not "did it just close" but "is it closed and has it been paid", and the answer is a
 * row in the result store.
 *
 * <p>That survives everything. A server down through the whole judging phase comes back, notices a closed
 * contest with no result, and settles it. A server that crashed halfway through paying settles it again,
 * because the result is written before anybody is paid and a settled contest is never settled twice. A
 * contest an operator reloads is the same contest, because the answer is in the store and not in memory.
 *
 * <p>The result is written first and the paying happens afterwards, which is deliberate and is the opposite
 * of the order a claim uses. A claim can be undone by giving the money back; a contest cannot be unclosed,
 * and paying twice is worse than a payment an operator has to make by hand once.
 */
@NullMarked
public final class SettleContest {

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** It is settled, and these are the places to pay, best first. */
        record Settled(List<ContestResult> places) implements Outcome {}

        /** It is not over yet. */
        record NotClosed(ContestPhase phase) implements Outcome {}

        /** It was settled before, so nothing happened. */
        record AlreadySettled() implements Outcome {}

        /** It is over and nobody entered, so there is nothing to settle. */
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

    /**
     * Settle a contest if it is over and has not been settled.
     *
     * <p>Safe to call as often as anybody likes, which is what lets a timer ask about every contest every
     * minute without any of them needing to remember anything.
     */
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
        // Written before anybody is paid. A crash between the two costs one payout that an operator makes
        // by hand; a crash the other way round pays the whole ladder twice, every time the server restarts.
        results.save(places);
        return new Outcome.Settled(places);
    }

    /** How a contest ended, for a result screen or a hall of fame. */
    public List<ContestResult> resultOf(String contest) {
        Objects.requireNonNull(contest, "contest");
        return results.of(contest);
    }

    /** The honour a plot wears, when it has won something. */
    public Optional<ContestResult> honourOf(com.uxplima.plots.domain.PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return results.honourOf(plot);
    }
}
