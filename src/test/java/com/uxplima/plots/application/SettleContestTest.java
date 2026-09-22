package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Stars;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSchedule;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.ContestVote;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.Judging;
import com.uxplima.plots.domain.contest.Repeat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Working out how a contest ended, once.
 *
 * <p>The once is the whole of it, and it is not a flag anywhere. A contest's phase is read off the clock,
 * so there is no moment when judging closes, only a moment after which it is closed: the question is not
 * "did it just close" but "is it closed and has it been paid", and the answer is a row in the result store.
 * The cases below are the three ways a server finds out, and all three have to give the same answer.
 *
 * <p><b>Once per run, and requirement fifty seven is why.</b> A contest may repeat, weekly or monthly, and
 * a repeating contest is one file read again and again rather than a new file each time. So the row that
 * says it has been paid was a row about the contest, and a weekly contest was announced, built, judged and
 * paid once and then ran every week after that with nothing happening at all. Every part of it worked:
 * people entered, people voted, judging closed, and the sweep looked at it and said it had already been
 * dealt with.
 *
 * <p>The row is read against the run the clock is in now, off the moment judging closed, so a result from
 * a run before this one is not this run's result. No column was added for it: a run is a stretch of time
 * and a result already carries a time.
 *
 * <p>Requirement fifty ends here: every member of a team is paid and the result names the team. Paying
 * the place once and asking four people to divide it would start an argument every month, and a result
 * that named whoever happened to be first in a set would name a different person after a restart.
 */
final class SettleContestTest {

    private static final Instant OPENS = Instant.parse("2026-10-05T18:00:00Z");
    private static final Instant JUDGING = OPENS.plus(Duration.ofHours(26));
    private static final Instant AFTER = OPENS.plus(Duration.ofDays(30));

    private final UUID builder = UUID.randomUUID();
    private final UUID mate = UUID.randomUUID();
    private final UUID visitor = UUID.randomUUID();
    private final PlotId plot = PlotId.of("creative", 1, 2);
    private final PlotId other = PlotId.of("creative", 3, 4);

    private final FakeContestEntryRepository entries = new FakeContestEntryRepository();
    private final FakeContestVoteRepository votes = new FakeContestVoteRepository();
    private final FakeContestResultRepository results = new FakeContestResultRepository();

    private Instant now = JUDGING;

    private final Clock clock = new Clock() {

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };

    private final JudgeEntry judging = new JudgeEntry(
            entries,
            votes,
            (player, where) -> Duration.ofHours(1),
            (player, contest) -> false,
            clock,
            new FakePlotRepository());

    private final SettleContest settling = new SettleContest(judging, results, clock);

    @Nested
    @DisplayName("settling")
    final class Settling {

        @Test
        @DisplayName("writes a place for every entry, best first")
        void writesEveryPlace() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));
            entries.save(ContestEntry.alone("build-off", other, mate, OPENS.plusSeconds(60)));
            judging.judge(visitor, contest(), plot, Map.of(ContestVote.OVERALL, new Stars(3)));
            judging.judge(visitor, contest(), other, Map.of(ContestVote.OVERALL, new Stars(5)));

            now = AFTER;

            assertThat(settling.run(contest()))
                    .asInstanceOf(
                            org.assertj.core.api.InstanceOfAssertFactories.type(SettleContest.Outcome.Settled.class))
                    .satisfies(settled -> {
                        assertThat(settled.places()).hasSize(2);
                        assertThat(settled.places().get(0).place()).isEqualTo(1);
                        assertThat(settled.places().get(0).plot()).isEqualTo(other);
                        assertThat(settled.places().get(0).isWinner()).isTrue();
                        assertThat(settled.places().get(1).place()).isEqualTo(2);
                    });
        }

        @Test
        @DisplayName("names everybody behind a team, because a team is paid member by member")
        void namesEverybodyBehindATeam() {
            entries.save(
                    ContestEntry.team("build-off", plot, Set.of(builder, mate), "The Bricklayers", builder, OPENS));
            now = AFTER;

            SettleContest.Outcome outcome = settling.run(contest());

            assertThat(outcome)
                    .asInstanceOf(
                            org.assertj.core.api.InstanceOfAssertFactories.type(SettleContest.Outcome.Settled.class))
                    .satisfies(settled -> {
                        assertThat(settled.places().get(0).paid()).containsExactlyInAnyOrder(builder, mate);
                        assertThat(settled.places().get(0).team()).contains("The Bricklayers");
                    });
        }

        @Test
        @DisplayName("happens once, however many times anybody asks")
        void happensOnce() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));
            now = AFTER;

            assertThat(settling.run(contest())).isInstanceOf(SettleContest.Outcome.Settled.class);

            // The sweep runs every minute for ever afterwards. None of those is a second payout.
            for (int index = 0; index < 20; index++) {
                assertThat(settling.run(contest())).isInstanceOf(SettleContest.Outcome.AlreadySettled.class);
            }
            assertThat(results.writes).isEqualTo(1);
        }

        @Test
        @DisplayName("settles every run of a contest that repeats, not the first one only")
        void settlesEveryRun() {
            ContestSpec weekly = weekly();
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));
            now = OPENS.plus(Duration.ofDays(4));

            assertThat(settling.run(weekly)).isInstanceOf(SettleContest.Outcome.Settled.class);
            assertThat(settling.run(weekly)).isInstanceOf(SettleContest.Outcome.AlreadySettled.class);

            // A week later it is the same file, the same id and a different run. The entries of the run
            // that ended are gone by now, so this one is whoever entered this week.
            entries.forget("build-off");
            now = OPENS.plus(Duration.ofDays(7));
            entries.save(ContestEntry.alone("build-off", other, mate, now));
            now = OPENS.plus(Duration.ofDays(11));

            assertThat(settling.run(weekly))
                    .describedAs("a weekly contest that settled once and never again is a weekly contest"
                            + " that happened once, with nothing anywhere saying so")
                    .isInstanceOf(SettleContest.Outcome.Settled.class);
            assertThat(results.writes).isEqualTo(2);
        }

        @Test
        @DisplayName("does not settle a run twice because an older run was settled")
        void doesNotConfuseTheRuns() {
            ContestSpec weekly = weekly();
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));
            now = OPENS.plus(Duration.ofDays(4));
            settling.run(weekly);

            // Still the first run, however many times the sweep looks at it.
            now = OPENS.plus(Duration.ofDays(6));

            assertThat(settling.run(weekly)).isInstanceOf(SettleContest.Outcome.AlreadySettled.class);
            assertThat(results.writes).isEqualTo(1);
        }

        @Test
        @DisplayName("settles a contest that closed while the server was down, on the first look afterwards")
        void catchesUpAfterARestart() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));

            // Nothing ran through the whole judging phase. Nothing had to.
            now = AFTER;

            assertThat(settling.run(contest())).isInstanceOf(SettleContest.Outcome.Settled.class);
        }
    }

    @Nested
    @DisplayName("not settling")
    final class NotSettling {

        @Test
        @DisplayName("waits while the contest is still running, in every phase but closed")
        void waitsForTheEnd() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));

            now = OPENS.minus(Duration.ofHours(1));
            assertThat(settling.run(contest())).isEqualTo(new SettleContest.Outcome.NotClosed(ContestPhase.ANNOUNCED));

            now = OPENS.plus(Duration.ofHours(1));
            assertThat(settling.run(contest())).isEqualTo(new SettleContest.Outcome.NotClosed(ContestPhase.BUILDING));

            now = JUDGING;
            assertThat(settling.run(contest())).isEqualTo(new SettleContest.Outcome.NotClosed(ContestPhase.JUDGING));

            assertThat(results.writes).isZero();
        }

        @Test
        @DisplayName("says so when a contest ended with nobody in it")
        void saysWhenNobodyEntered() {
            now = AFTER;

            assertThat(settling.run(contest())).isInstanceOf(SettleContest.Outcome.NoEntries.class);
            assertThat(results.writes).isZero();
        }
    }

    /** The same contest, asked to come round every week. */
    private static ContestSpec weekly() {
        ContestSpec once = contest();
        return new ContestSpec(
                once.id(),
                once.name(),
                once.theme(),
                once.description(),
                once.hideThemeUntilBuilding(),
                once.hideBuilderUntilResult(),
                once.mode(),
                once.fresh(),
                once.entryFee(),
                once.capacity(),
                new ContestSchedule(
                        OPENS, Duration.ofHours(24), Duration.ofHours(1), Duration.ofHours(48), Repeat.WEEKLY),
                once.judging());
    }

    private static ContestSpec contest() {
        return new ContestSpec(
                "build-off",
                "The Build Off",
                "A lighthouse",
                "",
                false,
                false,
                EntryMode.OWN_PLOT,
                null,
                null,
                0,
                new ContestSchedule(
                        OPENS, Duration.ofHours(24), Duration.ofHours(1), Duration.ofHours(48), Repeat.ONCE),
                new Judging(1.0d, 0.0d, Duration.ofSeconds(60), "", Set.of(), List.of()));
    }
}
