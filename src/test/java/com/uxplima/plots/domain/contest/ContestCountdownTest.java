package com.uxplima.plots.domain.contest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * What a boss bar draws, which is a number worked out from the clock and never counted down.
 *
 * <p>The cases below are the ones a counted-down bar gets wrong and nothing says so. A bar that is a stored
 * number is wrong after a restart, wrong after a lag spike, and wrong on a server whose tick loop runs
 * slowly. A bar read from the clock is right in all three without knowing about any of them, and these
 * tests are how that stays true.
 */
final class ContestCountdownTest {

    private static final Instant OPENS = Instant.parse("2026-09-01T12:00:00Z");

    /** Twenty four hours building, twelve locked, forty eight judging. */
    private static ContestSchedule schedule() {
        return new ContestSchedule(
                OPENS, Duration.ofHours(24), Duration.ofHours(12), Duration.ofHours(48), Repeat.ONCE);
    }

    private static Instant after(Duration from) {
        return OPENS.plus(from);
    }

    @Nested
    @DisplayName("how much of the phase is left")
    final class Fraction {

        @Test
        @DisplayName("is all of it the moment a phase starts")
        void full() {
            assertThat(schedule().phaseLeftFractionAt(OPENS)).isEqualTo(1.0d, within(0.001d));
        }

        @Test
        @DisplayName("is half of it halfway through")
        void half() {
            assertThat(schedule().phaseLeftFractionAt(after(Duration.ofHours(12))))
                    .isEqualTo(0.5d, within(0.001d));
        }

        @Test
        @DisplayName("restarts at the top when the next phase begins")
        void restarts() {
            // One millisecond into the locked phase. A bar that ran on from the building phase would be
            // sitting at nothing while twelve hours of it are still to come.
            Instant justLocked = after(Duration.ofHours(24)).plusMillis(1);

            assertThat(schedule().phaseAt(justLocked)).isEqualTo(ContestPhase.LOCKED);
            assertThat(schedule().phaseLeftFractionAt(justLocked)).isEqualTo(1.0d, within(0.001d));
        }

        @Test
        @DisplayName("is measured against its own phase and not against the whole contest")
        void perPhase() {
            // Six hours into the twelve hour locked phase, which is thirty hours into an eighty four hour
            // contest. Half, not nearly two thirds.
            assertThat(schedule().phaseLeftFractionAt(after(Duration.ofHours(30))))
                    .isEqualTo(0.5d, within(0.001d));
        }

        @Test
        @DisplayName("is nothing once the contest is over")
        void closed() {
            assertThat(schedule().phaseLeftFractionAt(after(Duration.ofDays(30))))
                    .isEqualTo(0.0d, within(0.001d));
        }

        @Test
        @DisplayName("never goes below nothing or above all of it")
        void clamped() {
            for (long hours = -100; hours < 200; hours += 7) {
                double fraction = schedule().phaseLeftFractionAt(after(Duration.ofHours(hours)));
                assertThat(fraction).describedAs("%d hours in", hours).isBetween(0.0d, 1.0d);
            }
        }
    }

    @Nested
    @DisplayName("how long is left")
    final class Left {

        @Test
        @DisplayName("counts to the end of the phase and not to the end of the contest")
        void toThePhase() {
            assertThat(schedule().phaseLeftAt(after(Duration.ofHours(20)))).isEqualTo(Duration.ofHours(4));
        }

        @Test
        @DisplayName("is the same answer whenever it is asked, because it is read and not counted")
        void readNotCounted() {
            ContestSchedule schedule = schedule();
            Instant at = after(Duration.ofHours(20));

            // Asked a thousand times, which is what a bar redrawn every second for a quarter of an hour
            // does. A bar that decremented anything would be sixteen minutes out by the end.
            for (int asked = 0; asked < 1000; asked++) {
                assertThat(schedule.phaseLeftAt(at)).isEqualTo(Duration.ofHours(4));
            }
        }
    }

    @Nested
    @DisplayName("a repeating contest")
    final class Repeating {

        @Test
        @DisplayName("counts down its own run rather than the first one")
        void thisRun() {
            ContestSchedule weekly = new ContestSchedule(
                    OPENS, Duration.ofHours(24), Duration.ofHours(12), Duration.ofHours(48), Repeat.WEEKLY);

            // Five weeks and twenty hours on. A schedule that answered from run one would count down to a
            // moment five weeks ago.
            Instant at = after(Duration.ofDays(35).plusHours(20));

            assertThat(weekly.phaseAt(at)).isEqualTo(ContestPhase.BUILDING);
            assertThat(weekly.phaseLeftAt(at)).isEqualTo(Duration.ofHours(4));
        }
    }
}
