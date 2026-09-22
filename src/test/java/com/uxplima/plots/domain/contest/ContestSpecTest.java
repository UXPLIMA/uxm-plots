package com.uxplima.plots.domain.contest;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * What a contest keeps back, and until when.
 *
 * <p>Two things may be kept back and they are kept back for different reasons, so they are let go at
 * different moments. Requirement fifty two: a theme may stay hidden until the build phase opens, because
 * a theme known a week early is a week of building before anybody is allowed to start, which is a contest
 * decided before it opens. Requirement fifty five: a contest may hide the builder's name until the result,
 * because a vote on a name is a vote on a friend.
 *
 * <p>Both are the operator's decision and both default to telling. A plugin that kept a theme back on a
 * contest that never asked it to would be a plugin deciding how somebody else's contest is run.
 *
 * <p>The moments are the cases worth writing. A rule that lets go one tick late is a rule that holds
 * through the whole of the phase it was supposed to open in, and nobody would report it: the theme turns
 * up eventually and the contest looks like it started slowly.
 */
final class ContestSpecTest {

    private static final Instant OPENS = Instant.parse("2026-10-05T18:00:00Z");
    private static final Duration BUILDING = Duration.ofHours(24);
    private static final Duration LOCKED = Duration.ofHours(1);
    private static final Duration JUDGING = Duration.ofDays(2);

    @Nested
    @DisplayName("the theme")
    final class Themes {

        @Test
        @DisplayName("is read straight away on a contest that keeps nothing back")
        void isOpenByDefault() {
            ContestSpec open = contest(false, false);

            assertThat(open.themeAt(OPENS.minus(Duration.ofDays(3)))).isEqualTo("A lighthouse");
            assertThat(open.themeAt(OPENS)).isEqualTo("A lighthouse");
        }

        @Test
        @DisplayName("is kept back while the contest is only announced")
        void isHiddenWhileAnnounced() {
            ContestSpec hidden = contest(true, false);

            assertThat(hidden.themeAt(OPENS.minus(Duration.ofDays(3))))
                    .describedAs("a theme known a week early is a week of building before anybody is"
                            + " allowed to start, which is a contest decided before it opens")
                    .isEmpty();
        }

        @Test
        @DisplayName("is let go the moment building opens, not a tick later")
        void isLetGoWhenBuildingOpens() {
            ContestSpec hidden = contest(true, false);

            assertThat(hidden.themeAt(OPENS.minusMillis(1))).isEmpty();
            assertThat(hidden.themeAt(OPENS))
                    .describedAs("a rule that lets go one tick late holds through the whole phase it was"
                            + " meant to open, and nobody reports it: the theme turns up eventually")
                    .isEqualTo("A lighthouse");
        }

        @Test
        @DisplayName("stays readable for the rest of the contest, including after it closes")
        void staysReadableAfterwards() {
            ContestSpec hidden = contest(true, false);

            assertThat(hidden.themeAt(OPENS.plus(BUILDING))).isEqualTo("A lighthouse");
            assertThat(hidden.themeAt(OPENS.plus(Duration.ofDays(30)))).isEqualTo("A lighthouse");
        }
    }

    @Nested
    @DisplayName("the builder's name")
    final class Builders {

        @Test
        @DisplayName("is said all along on a contest that keeps nothing back")
        void isSaidByDefault() {
            ContestSpec open = contest(false, false);

            assertThat(open.namesTheBuilderAt(OPENS)).isTrue();
            assertThat(open.namesTheBuilderAt(OPENS.plus(BUILDING))).isTrue();
        }

        @Test
        @DisplayName("is kept back through building, the lock and the judging")
        void isHiddenUntilTheResult() {
            ContestSpec hidden = contest(false, true);

            assertThat(hidden.namesTheBuilderAt(OPENS)).isFalse();
            assertThat(hidden.namesTheBuilderAt(OPENS.plus(BUILDING))).isFalse();
            assertThat(hidden.namesTheBuilderAt(OPENS.plus(BUILDING).plus(LOCKED)))
                    .describedAs("judging is the phase it exists for: a vote on a name is a vote on a" + " friend")
                    .isFalse();
        }

        @Test
        @DisplayName("is said the moment judging closes, which is when the result is")
        void isSaidWhenJudgingCloses() {
            ContestSpec hidden = contest(false, true);
            Instant closes = OPENS.plus(BUILDING).plus(LOCKED).plus(JUDGING);

            assertThat(hidden.namesTheBuilderAt(closes.minusMillis(1))).isFalse();
            assertThat(hidden.namesTheBuilderAt(closes)).isTrue();
        }

        @Test
        @DisplayName("is the contest's answer and never the entry's, so the two cannot disagree")
        void isOneAnswer() {
            ContestSpec hidden = contest(false, true);
            ContestSpec open = contest(false, false);

            // Two contests, the same moment, two answers. Anything that read the entry instead would give
            // one answer for both, and the one it gave would be whichever the writer had in mind.
            assertThat(hidden.namesTheBuilderAt(OPENS)).isNotEqualTo(open.namesTheBuilderAt(OPENS));
        }
    }

    private static ContestSpec contest(boolean hideTheme, boolean hideBuilder) {
        return new ContestSpec(
                "build-off",
                "The Build Off",
                "A lighthouse",
                "",
                hideTheme,
                hideBuilder,
                EntryMode.OWN_PLOT,
                null,
                null,
                0,
                new ContestSchedule(OPENS, BUILDING, LOCKED, JUDGING, Repeat.ONCE),
                new Judging(1.0d, 0.0d, Duration.ofSeconds(60), "", Set.of(), List.of()));
    }
}
