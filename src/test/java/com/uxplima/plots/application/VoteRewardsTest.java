package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Stars;
import com.uxplima.plots.domain.contest.ContestVote;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Paying somebody for looking at a build and saying what they thought.
 *
 * <p>The cases below are the ones that decide whether the reward is a reward or a farm. A cap that counts
 * a whole history rather than a day never pays anybody twice. A cap that counts uptime rather than a day
 * resets whenever the host reboots. A cap counted per contest is five caps on a server with five contests.
 * And a cap that reset in the server's timezone rather than the operator's resets in the middle of the
 * evening for half the servers that use it.
 */
final class VoteRewardsTest {

    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

    /** Noon in Istanbul on a day with nothing special about it. */
    private static final Instant NOON = Instant.parse("2026-09-22T09:00:00Z");

    private final FakeContestVoteRepository votes = new FakeContestVoteRepository();

    private final UUID voter = UUID.randomUUID();

    private VoteRewards rewardsOf(int perDay, Instant now) {
        return new VoteRewards(votes, () -> new VoteRewards.Rules(perDay, ISTANBUL), Clock.fixed(now, ZoneOffset.UTC));
    }

    /** One vote by our voter, cast at the given moment, on an entry nobody else has touched. */
    private void voted(Instant when) {
        votes.save(new ContestVote(
                "autumn",
                new PlotId("creative", new PlotCoordinates(votes.castBy(voter).size(), 0)),
                voter,
                Map.of(ContestVote.OVERALL, Stars.parse(4).orElseThrow()),
                when,
                false));
    }

    @Nested
    @DisplayName("under the cap")
    final class Under {

        @Test
        @DisplayName("pays, and counts the vote just cast")
        void pays() {
            voted(NOON);

            assertThat(rewardsOf(10, NOON).earn(voter)).isEqualTo(new VoteRewards.Outcome.Earned(1, 10));
        }

        @Test
        @DisplayName("pays the last one the cap allows")
        void theLastOne() {
            for (int cast = 0; cast < 3; cast++) {
                voted(NOON);
            }

            assertThat(rewardsOf(3, NOON).earn(voter)).isEqualTo(new VoteRewards.Outcome.Earned(3, 3));
        }
    }

    @Nested
    @DisplayName("over the cap")
    final class Over {

        @Test
        @DisplayName("stops paying without stopping the vote")
        void stops() {
            for (int cast = 0; cast < 4; cast++) {
                voted(NOON);
            }

            assertThat(rewardsOf(3, NOON).earn(voter)).isEqualTo(new VoteRewards.Outcome.Capped(3));
        }
    }

    @Nested
    @DisplayName("the day")
    final class TheDay {

        @Test
        @DisplayName("is the operator's day, so yesterday's votes do not count")
        void yesterday() {
            voted(NOON.minusSeconds(86_400));
            voted(NOON.minusSeconds(2 * 86_400));
            voted(NOON);

            assertThat(rewardsOf(2, NOON).earn(voter)).isEqualTo(new VoteRewards.Outcome.Earned(1, 2));
        }

        @Test
        @DisplayName("turns over at midnight where the operator says it is midnight")
        void midnight() {
            // Half past eleven at night in Istanbul, which is half past eight in the morning UTC the same
            // day. A count that used UTC would put these two votes on one day and this one on another.
            Instant lateLastNight = Instant.parse("2026-09-21T20:30:00Z");
            Instant justAfterMidnight = Instant.parse("2026-09-21T21:30:00Z");
            voted(lateLastNight);
            voted(justAfterMidnight);

            assertThat(rewardsOf(1, justAfterMidnight).earn(voter))
                    .describedAs("the second vote fell on the next day in Istanbul, so it is the day's first")
                    .isEqualTo(new VoteRewards.Outcome.Earned(1, 1));
        }
    }

    @Nested
    @DisplayName("the count")
    final class TheCount {

        @Test
        @DisplayName("crosses contests, because the cap is on voting and not on one contest")
        void acrossContests() {
            votes.save(new ContestVote(
                    "autumn",
                    new PlotId("creative", new PlotCoordinates(1, 1)),
                    voter,
                    Map.of(ContestVote.OVERALL, Stars.parse(4).orElseThrow()),
                    NOON,
                    false));
            votes.save(new ContestVote(
                    "winter",
                    new PlotId("creative", new PlotCoordinates(2, 2)),
                    voter,
                    Map.of(ContestVote.OVERALL, Stars.parse(5).orElseThrow()),
                    NOON,
                    false));

            assertThat(rewardsOf(1, NOON).earn(voter))
                    .describedAs("somebody who could earn the cap in each of five contests at once would"
                            + " have five caps")
                    .isEqualTo(new VoteRewards.Outcome.Capped(1));
        }

        @Test
        @DisplayName("ignores what somebody else voted")
        void somebodyElse() {
            UUID other = UUID.randomUUID();
            votes.save(new ContestVote(
                    "autumn",
                    new PlotId("creative", new PlotCoordinates(3, 3)),
                    other,
                    Map.of(ContestVote.OVERALL, Stars.parse(4).orElseThrow()),
                    NOON,
                    false));
            voted(NOON);

            assertThat(rewardsOf(2, NOON).earn(voter)).isEqualTo(new VoteRewards.Outcome.Earned(1, 2));
        }
    }

    @Test
    @DisplayName("a cap of nothing pays nobody and counts nothing")
    void off() {
        voted(NOON);

        assertThat(rewardsOf(0, NOON).earn(voter)).isEqualTo(new VoteRewards.Outcome.Off());
    }

    @Test
    @DisplayName("a cap below nothing is refused rather than read as off")
    void negative() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new VoteRewards.Rules(-1, ISTANBUL))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
