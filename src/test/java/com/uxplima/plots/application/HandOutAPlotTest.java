package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.Afterwards;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestSchedule;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.FreshPlots;
import com.uxplima.plots.domain.contest.Judging;
import com.uxplima.plots.domain.contest.Repeat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Handing every entrant the same square of grass.
 *
 * <p>Requirement forty nine names two entry modes and this is the second of them: the contest hands every
 * entrant a fresh equal plot out of an area the operator set aside. The other is entered next door, in
 * {@code EnterContestTest}. A contest is one mode or the other and each refuses the other's ground.
 *
 * <p>The cases below are the ones that decide whether a competition is a competition. Two entrants on one
 * plot is two people building over each other. An entrant handed a plot that already has a house on it
 * builds over somebody's month of work. And a pool that keeps handing out after it is empty is a contest
 * whose last nine entrants all get the same plot.
 */
final class HandOutAPlotTest {

    private static final Instant OPENS = Instant.parse("2026-09-01T12:00:00Z");
    private static final Instant BUILDING = OPENS.plus(Duration.ofHours(1));
    private static final Instant JUDGING = OPENS.plus(Duration.ofHours(40));

    private final FakeContestEntryRepository entries = new FakeContestEntryRepository();
    private final FakePlotRepository plots = new FakePlotRepository();

    private HandOutAPlot handing(Instant now) {
        return new HandOutAPlot(entries, plots, Clock.fixed(now, ZoneOffset.UTC));
    }

    /** A pool of four plots: 0;0, 0;1, 1;0, 1;1. */
    private static ContestSpec contest(int capacity) {
        return contest(capacity, new PlotCoordinates(0, 0), new PlotCoordinates(1, 1));
    }

    private static ContestSpec contest(int capacity, PlotCoordinates from, PlotCoordinates to) {
        return new ContestSpec(
                "build-off",
                "The Build Off",
                "A lighthouse",
                "",
                false,
                false,
                EntryMode.FRESH_PLOT,
                new FreshPlots("creative", from, to, Afterwards.RETURN_TO_THE_POOL),
                null,
                capacity,
                new ContestSchedule(
                        OPENS, Duration.ofHours(24), Duration.ofHours(12), Duration.ofHours(48), Repeat.ONCE),
                new Judging(1.0d, 0.0d, Duration.ofSeconds(60), "", Set.of(), List.of()));
    }

    private static PlotId plot(int x, int z) {
        return PlotId.of("creative", x, z);
    }

    @Nested
    @DisplayName("what an entrant gets")
    final class WhatTheyGet {

        @Test
        @DisplayName("is the first plot in the pool")
        void thefirst() {
            HandOutAPlot.Outcome outcome = handing(BUILDING).give(UUID.randomUUID(), contest(0), null);

            assertThat(outcome).isInstanceOf(HandOutAPlot.Outcome.Given.class);
            assertThat(((HandOutAPlot.Outcome.Given) outcome).entry().plot()).isEqualTo(plot(0, 0));
        }

        @Test
        @DisplayName("is never a plot somebody else was given")
        void neverTheSameTwice() {
            HandOutAPlot handing = handing(BUILDING);
            ContestSpec contest = contest(0);

            List<PlotId> given = List.of(
                    plotOf(handing.give(UUID.randomUUID(), contest, null)),
                    plotOf(handing.give(UUID.randomUUID(), contest, null)),
                    plotOf(handing.give(UUID.randomUUID(), contest, null)));

            assertThat(given).doesNotHaveDuplicates().containsExactly(plot(0, 0), plot(0, 1), plot(1, 0));
        }

        @Test
        @DisplayName("is never a plot somebody owns")
        void neverSomebodysHouse() {
            plots.save(Plot.claimedBy(plot(0, 0), UUID.randomUUID(), OPENS));

            HandOutAPlot.Outcome outcome = handing(BUILDING).give(UUID.randomUUID(), contest(0), null);

            // Drawing the pool over ground somebody had already claimed is an operator's mistake, and the
            // one thing it must not cost is the house. Skipped rather than refused: the rest of the pool
            // is perfectly good ground.
            assertThat(plotOf(outcome)).isEqualTo(plot(0, 1));
        }

        @Test
        @DisplayName("is not claimed, because the entry is what lets them build")
        void notClaimed() {
            UUID entrant = UUID.randomUUID();

            handing(BUILDING).give(entrant, contest(0), null);

            assertThat(plots.find(plot(0, 0)))
                    .describedAs("a hand-out that wrote a claim would cost the entrant a plot off their"
                            + " limit and leave the plugin with a plot to take back")
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("running out")
    final class RunningOut {

        @Test
        @DisplayName("says so rather than handing the last plot out twice")
        void empty() {
            HandOutAPlot handing = handing(BUILDING);
            ContestSpec contest = contest(0, new PlotCoordinates(0, 0), new PlotCoordinates(0, 0));
            handing.give(UUID.randomUUID(), contest, null);

            assertThat(handing.give(UUID.randomUUID(), contest, null))
                    .isEqualTo(new HandOutAPlot.Outcome.NoGroundLeft(1));
        }

        @Test
        @DisplayName("honours a capacity smaller than the pool")
        void capacity() {
            HandOutAPlot handing = handing(BUILDING);
            ContestSpec contest = contest(2);
            handing.give(UUID.randomUUID(), contest, null);
            handing.give(UUID.randomUUID(), contest, null);

            assertThat(handing.give(UUID.randomUUID(), contest, null))
                    .describedAs("an operator who writes two over a pool of four has written two")
                    .isEqualTo(new HandOutAPlot.Outcome.NoGroundLeft(2));
        }

        @Test
        @DisplayName("is the pool when the file asks for more than there is ground")
        void capacityBiggerThanThePool() {
            ContestSpec contest = contest(50);

            assertThat(contest.room())
                    .describedAs("fifty over a pool of four is four, and the ground cannot be argued with")
                    .isEqualTo(4);
        }
    }

    @Nested
    @DisplayName("the refusals")
    final class Refusals {

        @Test
        @DisplayName("nobody enters twice")
        void twice() {
            HandOutAPlot handing = handing(BUILDING);
            ContestSpec contest = contest(0);
            UUID entrant = UUID.randomUUID();
            handing.give(entrant, contest, null);

            assertThat(handing.give(entrant, contest, null)).isInstanceOf(HandOutAPlot.Outcome.AlreadyIn.class);
            assertThat(entries.of("build-off")).hasSize(1);
        }

        @Test
        @DisplayName("nobody enters once judging has started")
        void tooLate() {
            assertThat(handing(JUDGING).give(UUID.randomUUID(), contest(0), null))
                    .isInstanceOf(HandOutAPlot.Outcome.NotAccepting.class);
        }

        @Test
        @DisplayName("a contest that takes a build you already own hands out nothing")
        void wrongMode() {
            ContestSpec showcase = new ContestSpec(
                    "showcase",
                    "Showcase",
                    "Anything",
                    "",
                    false,
                    false,
                    EntryMode.OWN_PLOT,
                    null,
                    null,
                    0,
                    new ContestSchedule(
                            OPENS, Duration.ofHours(24), Duration.ofHours(12), Duration.ofHours(48), Repeat.ONCE),
                    new Judging(1.0d, 0.0d, Duration.ofSeconds(60), "", Set.of(), List.of()));

            assertThat(handing(BUILDING).give(UUID.randomUUID(), showcase, null))
                    .isEqualTo(new HandOutAPlot.Outcome.WrongMode(EntryMode.OWN_PLOT));
        }
    }

    @Test
    @DisplayName("a team gets one plot and keeps its name")
    void ateam() {
        HandOutAPlot.Outcome outcome = handing(BUILDING).give(UUID.randomUUID(), contest(0), "The Masons");

        ContestEntry entry = ((HandOutAPlot.Outcome.Given) outcome).entry();
        assertThat(entry.teamName()).isEqualTo("The Masons");
        assertThat(entry.plot()).isEqualTo(plot(0, 0));
    }

    private static PlotId plotOf(HandOutAPlot.Outcome outcome) {
        return ((HandOutAPlot.Outcome.Given) outcome).entry().plot();
    }
}
