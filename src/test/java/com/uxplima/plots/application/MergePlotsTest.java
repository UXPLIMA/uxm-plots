package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.merge.Merged;
import com.uxplima.plots.domain.merge.Side;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Holding plots as one.
 *
 * <p>The two cases worth the most here are the refusals. A merge hands one plot's flags, trust list and
 * settings to the other half, so a trusted member who could merge would be a way of handing over somebody
 * else's keys by standing in their garden. And a root that moved would orphan every snapshot, contest record
 * and vote written against it.
 */
final class MergePlotsTest {

    private static final Instant WHEN = Instant.parse("2026-09-22T12:00:00Z");

    private final FakePlotRepository plots = new FakePlotRepository();
    private final FakeMergeRepository merges = new FakeMergeRepository();
    private final MergePlots merging = new MergePlots(plots, merges);

    private final UUID owner = UUID.randomUUID();
    private final UUID neighbour = UUID.randomUUID();

    private static PlotId at(int x, int z) {
        return new PlotId("creative", new PlotCoordinates(x, z));
    }

    private void claimed(PlotId id, UUID by) {
        plots.save(Plot.claimedBy(id, by, WHEN));
    }

    private void bothMine() {
        claimed(at(0, 0), owner);
        claimed(at(1, 0), owner);
    }

    @Nested
    @DisplayName("joining")
    final class Joining {

        @Test
        @DisplayName("holds the two as one group")
        void two() {
            bothMine();

            MergePlots.Outcome outcome = merging.merge(owner, at(0, 0), Side.EAST, 4);

            assertThat(outcome).isInstanceOf(MergePlots.Outcome.Joined.class);
            assertThat(merging.groupOf(at(1, 0)))
                    .map(Merged::root)
                    .describedAs("the neighbour answers with the plot the owner was standing on")
                    .contains(at(0, 0));
        }

        @Test
        @DisplayName("grows an existing group rather than starting a second one")
        void three() {
            bothMine();
            claimed(at(2, 0), owner);
            merging.merge(owner, at(0, 0), Side.EAST, 4);

            merging.merge(owner, at(1, 0), Side.EAST, 4);

            assertThat(merges.size()).isEqualTo(1);
            assertThat(merging.groupOf(at(2, 0))).map(Merged::size).contains(3);
        }

        @Test
        @DisplayName("keeps the root it started with, whichever plot is asked from")
        void therootNeverMoves() {
            bothMine();
            claimed(at(2, 0), owner);
            merging.merge(owner, at(0, 0), Side.EAST, 4);

            // Asked from the far end this time. A root that moved would orphan every snapshot, contest
            // record and vote already written against the first one.
            merging.merge(owner, at(1, 0), Side.EAST, 4);

            assertThat(merging.groupOf(at(2, 0))).map(Merged::root).contains(at(0, 0));
        }

        @Test
        @DisplayName("says so rather than growing when they are already one")
        void already() {
            bothMine();
            merging.merge(owner, at(0, 0), Side.EAST, 4);

            assertThat(merging.merge(owner, at(0, 0), Side.EAST, 4)).isInstanceOf(MergePlots.Outcome.AlreadyOne.class);
            assertThat(merges.size()).isEqualTo(1);
        }

        @Test
        @DisplayName("reaches the right neighbour for every direction")
        void everyDirection() {
            claimed(at(5, 5), owner);
            claimed(at(5, 4), owner);
            claimed(at(5, 6), owner);
            claimed(at(6, 5), owner);
            claimed(at(4, 5), owner);

            merging.merge(owner, at(5, 5), Side.NORTH, 9);
            merging.merge(owner, at(5, 5), Side.SOUTH, 9);
            merging.merge(owner, at(5, 5), Side.EAST, 9);
            merging.merge(owner, at(5, 5), Side.WEST, 9);

            assertThat(merging.groupOf(at(5, 5)))
                    .map(Merged::members)
                    .contains(Set.of(at(5, 5), at(5, 4), at(5, 6), at(6, 5), at(4, 5)));
        }
    }

    @Nested
    @DisplayName("the refusals")
    final class Refusals {

        @Test
        @DisplayName("somebody else's plot, however much they trust you")
        void notTheirs() {
            claimed(at(0, 0), owner);
            plots.save(Plot.claimedBy(at(1, 0), neighbour, WHEN)
                    .withMember(owner, Set.of(TrustGrade.SETTINGS, TrustGrade.BUILD)));

            // Merging hands one plot's flags and trust list to the other half. A trusted member who could
            // do it would be a way of handing over somebody else's keys by standing in their garden.
            assertThat(merging.merge(owner, at(0, 0), Side.EAST, 4))
                    .isEqualTo(new MergePlots.Outcome.NotTheirs(at(1, 0)));
            assertThat(merges.size()).isZero();
        }

        @Test
        @DisplayName("a plot nobody owns")
        void unclaimed() {
            claimed(at(0, 0), owner);

            assertThat(merging.merge(owner, at(0, 0), Side.EAST, 4))
                    .isEqualTo(new MergePlots.Outcome.NotClaimed(at(1, 0)));
        }

        @Test
        @DisplayName("a group bigger than they may hold")
        void tooMany() {
            bothMine();
            claimed(at(2, 0), owner);
            merging.merge(owner, at(0, 0), Side.EAST, 2);

            assertThat(merging.merge(owner, at(1, 0), Side.EAST, 2)).isEqualTo(new MergePlots.Outcome.TooMany(2));
            assertThat(merging.groupOf(at(0, 0))).map(Merged::size).contains(2);
        }
    }

    @Nested
    @DisplayName("parting")
    final class Parting {

        @Test
        @DisplayName("gives every plot back on its own")
        void parts() {
            bothMine();
            merging.merge(owner, at(0, 0), Side.EAST, 4);

            assertThat(merging.unmerge(owner, at(1, 0)))
                    .isEqualTo(new MergePlots.Outcome.Parted(Set.of(at(0, 0), at(1, 0))));
            assertThat(merging.groupOf(at(0, 0))).isEmpty();
            assertThat(merging.groupOf(at(1, 0))).isEmpty();
        }

        @Test
        @DisplayName("touches nobody's plot row, so the builds and the owners are exactly as they were")
        void nothingIsDestroyed() {
            bothMine();
            Plot before = plots.find(at(1, 0)).orElseThrow();
            merging.merge(owner, at(0, 0), Side.EAST, 4);

            merging.unmerge(owner, at(0, 0));

            assertThat(plots.find(at(1, 0))).contains(before);
        }

        @Test
        @DisplayName("says there was nothing to part")
        void nothing() {
            claimed(at(0, 0), owner);

            assertThat(merging.unmerge(owner, at(0, 0))).isEqualTo(new MergePlots.Outcome.NotMerged(at(0, 0)));
        }
    }
}
