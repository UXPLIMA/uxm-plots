package com.uxplima.plots.domain.contest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * When a contest does each of its five things.
 *
 * <p>The case that carries the feature is the restart. A phase worked out from the clock needs no catching
 * up, so a server that was down through the whole of the building phase comes back into judging with
 * nothing having to run. A plugin with a stored phase has to write the code that fixes that, and that code
 * only ever runs on the morning it is needed.
 *
 * <p>The other case that matters is the repeat. A contest that has run for a year is the same four numbers
 * it was written with, folded back into the first run, so there is no list of runs to keep and nothing to
 * go wrong on the fifty second one.
 */
final class ContestScheduleTest {

    private static final Instant MONDAY = Instant.parse("2026-10-05T18:00:00Z");

    private final ContestSchedule once =
            new ContestSchedule(MONDAY, Duration.ofHours(72), Duration.ofHours(12), Duration.ofHours(48), Repeat.ONCE);

    @Nested
    @DisplayName("the five phases")
    final class Phases {

        @Test
        @DisplayName("run in order, and a contest is always in exactly one of them")
        void runInOrder() {
            assertThat(once.phaseAt(MONDAY.minus(Duration.ofDays(1)))).isEqualTo(ContestPhase.ANNOUNCED);
            assertThat(once.phaseAt(MONDAY)).isEqualTo(ContestPhase.BUILDING);
            assertThat(once.phaseAt(MONDAY.plus(Duration.ofHours(71)))).isEqualTo(ContestPhase.BUILDING);
            assertThat(once.phaseAt(MONDAY.plus(Duration.ofHours(73)))).isEqualTo(ContestPhase.LOCKED);
            assertThat(once.phaseAt(MONDAY.plus(Duration.ofHours(85)))).isEqualTo(ContestPhase.JUDGING);
            assertThat(once.phaseAt(MONDAY.plus(Duration.ofHours(133)))).isEqualTo(ContestPhase.CLOSED);
        }

        @Test
        @DisplayName("need no catching up after a restart, because none of them was ever stored")
        void needNoCatchingUp() {
            // The server was down from before the announcement until the middle of judging. Nothing ran,
            // nothing was written down, and the answer is right anyway.
            assertThat(once.phaseAt(MONDAY.plus(Duration.ofHours(100)))).isEqualTo(ContestPhase.JUDGING);
        }

        @Test
        @DisplayName("freeze the entries from the moment building ends until judging closes")
        void freezeTheEntries() {
            assertThat(ContestPhase.BUILDING.entriesAreFrozen()).isFalse();
            assertThat(ContestPhase.LOCKED.entriesAreFrozen()).isTrue();
            assertThat(ContestPhase.JUDGING.entriesAreFrozen()).isTrue();
            assertThat(ContestPhase.CLOSED.entriesAreFrozen()).isFalse();
        }

        @Test
        @DisplayName("accept an entry only while people are building")
        void acceptEntriesWhileBuilding() {
            for (ContestPhase phase : ContestPhase.values()) {
                assertThat(phase.acceptsEntries()).describedAs("%s", phase).isEqualTo(phase == ContestPhase.BUILDING);
            }
        }
    }

    @Nested
    @DisplayName("the countdown")
    final class Countdown {

        @Test
        @DisplayName("is to the end of the phase somebody is looking at, not to the end of the contest")
        void countsTheCurrentPhase() {
            assertThat(once.phaseLeftAt(MONDAY.plus(Duration.ofHours(1)))).isEqualTo(Duration.ofHours(71));
            assertThat(once.phaseLeftAt(MONDAY.plus(Duration.ofHours(80)))).isEqualTo(Duration.ofHours(4));
        }

        @Test
        @DisplayName("is nothing once a contest that never repeats is over")
        void stopsAtTheEnd() {
            assertThat(once.phaseEndsAt(MONDAY.plus(Duration.ofDays(30)))).isEmpty();
            assertThat(once.phaseLeftAt(MONDAY.plus(Duration.ofDays(30)))).isZero();
        }

        @Test
        @DisplayName("counts down to the next announcement when the contest comes round again")
        void countsToTheNextRun() {
            ContestSchedule weekly = new ContestSchedule(
                    MONDAY, Duration.ofHours(24), Duration.ofHours(1), Duration.ofHours(24), Repeat.WEEKLY);

            // Two days in: this run is over and the next one has not started.
            Instant between = MONDAY.plus(Duration.ofHours(60));

            assertThat(weekly.phaseAt(between)).isEqualTo(ContestPhase.CLOSED);
            assertThat(weekly.phaseEndsAt(between)).contains(MONDAY.plus(Duration.ofDays(7)));
        }
    }

    @Nested
    @DisplayName("a contest that repeats")
    final class Repeats {

        @Test
        @DisplayName("is the same four numbers on its fifty second run as on its first")
        void foldsBackIntoTheFirstRun() {
            ContestSchedule weekly = new ContestSchedule(
                    MONDAY, Duration.ofHours(72), Duration.ofHours(12), Duration.ofHours(48), Repeat.WEEKLY);

            Instant aYearLater = MONDAY.plus(Duration.ofDays(7 * 52));

            assertThat(weekly.phaseAt(aYearLater)).isEqualTo(ContestPhase.BUILDING);
            assertThat(weekly.phaseAt(aYearLater.plus(Duration.ofHours(73)))).isEqualTo(ContestPhase.LOCKED);
        }

        @Test
        @DisplayName("keeps the day of the week, which a calendar month would not")
        void keepsTheDay() {
            assertThat(Repeat.MONTHLY.every()).contains(Duration.ofDays(28));
            assertThat(Repeat.WEEKLY.every()).contains(Duration.ofDays(7));
            assertThat(Repeat.ONCE.every()).isEmpty();
        }

        @Test
        @DisplayName("hands back its next run, which is one repeat on from the one holding now")
        void namesTheNextRun() {
            ContestSchedule weekly = new ContestSchedule(
                    MONDAY, Duration.ofHours(24), Duration.ofHours(1), Duration.ofHours(24), Repeat.WEEKLY);

            assertThat(weekly.nextRunFrom(MONDAY.plus(Duration.ofDays(10))))
                    .get()
                    .satisfies(next -> assertThat(next.announcedAt()).isEqualTo(MONDAY.plus(Duration.ofDays(14))));
            assertThat(once.nextRunFrom(MONDAY)).isEmpty();
        }
    }

    @Nested
    @DisplayName("a schedule an operator got wrong")
    final class Wrong {

        @Test
        @DisplayName("refuses a contest nobody could enter or vote in")
        void refusesAnEmptyPhase() {
            assertThatThrownBy(() -> new ContestSchedule(
                            MONDAY, Duration.ZERO, Duration.ofHours(1), Duration.ofHours(1), Repeat.ONCE))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("nobody can enter");
            assertThatThrownBy(() -> new ContestSchedule(
                            MONDAY, Duration.ofHours(1), Duration.ofHours(1), Duration.ZERO, Repeat.ONCE))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("nobody can vote");
        }

        @Test
        @DisplayName("allows no gap between building and judging, which is a choice rather than a mistake")
        void allowsNoGap() {
            ContestSchedule tight =
                    new ContestSchedule(MONDAY, Duration.ofHours(24), Duration.ZERO, Duration.ofHours(24), Repeat.ONCE);

            assertThat(tight.phaseAt(MONDAY.plus(Duration.ofHours(25)))).isEqualTo(ContestPhase.JUDGING);
        }
    }

    @Nested
    @DisplayName("ending a phase")
    final class EndingAPhase {

        @Test
        @DisplayName("moves the clock the contest is read against, so the phase ends on the second")
        void thephaseEndsNow() {
            Instant halfway = MONDAY.plus(Duration.ofHours(36));

            ContestSchedule ended = once.endingThePhaseNow(halfway).orElseThrow();

            assertThat(once.phaseAt(halfway))
                    .describedAs("building, with thirty six hours left of seventy two")
                    .isEqualTo(ContestPhase.BUILDING);
            assertThat(ended.phaseAt(halfway))
                    .describedAs("a phase is not a thing that can be ended: it is read off the clock, so"
                            + " ending one means moving the clock")
                    .isEqualTo(ContestPhase.LOCKED);
            assertThat(ended.lockedFrom()).isEqualTo(halfway);
        }

        @Test
        @DisplayName("keeps every length the operator wrote")
        void thelengthsAreKept() {
            ContestSchedule ended =
                    once.endingThePhaseNow(MONDAY.plus(Duration.ofHours(36))).orElseThrow();

            assertThat(ended.building()).isEqualTo(once.building());
            assertThat(ended.locked()).isEqualTo(once.locked());
            assertThat(ended.judging())
                    .describedAs("the phases after this one are still the ones they were written to be")
                    .isEqualTo(once.judging());
        }

        @Test
        @DisplayName("ends the announcement by opening the building, which is what staff mean by it")
        void endingTheAnnouncementOpensBuilding() {
            Instant before = MONDAY.minus(Duration.ofHours(5));

            ContestSchedule ended = once.endingThePhaseNow(before).orElseThrow();

            assertThat(once.phaseAt(before)).isEqualTo(ContestPhase.ANNOUNCED);
            assertThat(ended.phaseAt(before)).isEqualTo(ContestPhase.BUILDING);
            assertThat(ended.buildingFrom()).isEqualTo(before);
        }

        @Test
        @DisplayName("hands back nothing for a contest that is over, because there is no phase left")
        void aclosedContestHasNothingToEnd() {
            Instant after = MONDAY.plus(Duration.ofDays(30));

            assertThat(once.endingThePhaseNow(after))
                    .describedAs("a contest that ran once and finished is finished. Shifting its clock"
                            + " would start it again, which is not what anybody typing this means")
                    .isEmpty();
        }

        @Test
        @DisplayName("a repeating contest keeps repeating, moved back by the same amount")
        void arepeatKeepsItsBeat() {
            ContestSchedule weekly = new ContestSchedule(
                    MONDAY, Duration.ofHours(72), Duration.ofHours(12), Duration.ofHours(48), Repeat.WEEKLY);
            Instant inTheThirdRun = MONDAY.plus(Duration.ofDays(14)).plus(Duration.ofHours(36));

            ContestSchedule ended = weekly.endingThePhaseNow(inTheThirdRun).orElseThrow();

            assertThat(weekly.phaseAt(inTheThirdRun)).isEqualTo(ContestPhase.BUILDING);
            assertThat(ended.phaseAt(inTheThirdRun))
                    .describedAs("the run somebody is in is the one that ends, and the beat it repeats on"
                            + " is the one the operator wrote")
                    .isEqualTo(ContestPhase.LOCKED);
            assertThat(ended.repeat()).isEqualTo(Repeat.WEEKLY);
        }
    }
}
