package com.uxplima.plots.domain.expiry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * How long an owner may be away before their plot is anybody else's business.
 *
 * <p>The case that carries the design is the restart: a state worked out from when somebody was last seen
 * needs no catching up, so a server that was off for a fortnight comes back knowing exactly which plots
 * have expired. Every competitor keeps a column and a sweep, and the sweep is the thing that did not run.
 */
final class DormancyTest {

    private static final Instant NOW = Instant.parse("2026-10-05T18:00:00Z");

    private final Dormancy rules = new Dormancy(Duration.ofDays(30), Duration.ofDays(90), Duration.ofHours(24), false);

    @Nested
    @DisplayName("where an owner has got to")
    final class States {

        @Test
        @DisplayName("is active until they have been away long enough to be told")
        void staysActive() {
            assertThat(rules.stateAt(NOW.minus(Duration.ofDays(1)), NOW)).isEqualTo(Dormancy.State.ACTIVE);
            assertThat(rules.stateAt(NOW.minus(Duration.ofDays(29)), NOW)).isEqualTo(Dormancy.State.ACTIVE);
        }

        @Test
        @DisplayName("is warned between the two lengths, and marked past the second")
        void warnsThenMarks() {
            assertThat(rules.stateAt(NOW.minus(Duration.ofDays(30)), NOW)).isEqualTo(Dormancy.State.WARNED);
            assertThat(rules.stateAt(NOW.minus(Duration.ofDays(89)), NOW)).isEqualTo(Dormancy.State.WARNED);
            assertThat(rules.stateAt(NOW.minus(Duration.ofDays(90)), NOW)).isEqualTo(Dormancy.State.EXPIRED);
        }

        @Test
        @DisplayName("needs no catching up, because nothing about it was ever written down")
        void needsNoCatchingUp() {
            // The server was off for the whole of it. The answer is right anyway.
            assertThat(rules.stateAt(NOW.minus(Duration.ofDays(400)), NOW)).isEqualTo(Dormancy.State.EXPIRED);
        }

        @Test
        @DisplayName("is active for everybody when the operator turned the whole thing off")
        void obeysAZeroLength() {
            Dormancy off = new Dormancy(Duration.ofDays(30), Duration.ZERO, Duration.ofHours(24), false);

            assertThat(off.isOn()).isFalse();
            assertThat(off.stateAt(NOW.minus(Duration.ofDays(400)), NOW)).isEqualTo(Dormancy.State.ACTIVE);
        }

        @Test
        @DisplayName("marks without warning when the operator asked for no warning")
        void obeysAZeroWarning() {
            Dormancy blunt = new Dormancy(Duration.ZERO, Duration.ofDays(90), Duration.ofHours(24), false);

            assertThat(blunt.stateAt(NOW.minus(Duration.ofDays(60)), NOW)).isEqualTo(Dormancy.State.ACTIVE);
            assertThat(blunt.stateAt(NOW.minus(Duration.ofDays(90)), NOW)).isEqualTo(Dormancy.State.EXPIRED);
        }
    }

    @Nested
    @DisplayName("the countdown")
    final class Countdown {

        @Test
        @DisplayName("says how long a warned owner has, and nothing to anybody else")
        void countsOnlyForTheWarned() {
            assertThat(rules.leftAt(NOW.minus(Duration.ofDays(60)), NOW)).contains(Duration.ofDays(30));
            // Nothing to somebody who logged in yesterday, and nothing to somebody already marked: a
            // plugin that nagged the first would be noise, and one that counted down for the second would
            // be counting to a moment that has passed.
            assertThat(rules.leftAt(NOW.minus(Duration.ofDays(1)), NOW)).isEmpty();
            assertThat(rules.leftAt(NOW.minus(Duration.ofDays(200)), NOW)).isEmpty();
        }

        @Test
        @DisplayName("names the day a plot is marked")
        void namesTheDay() {
            Instant seen = NOW.minus(Duration.ofDays(10));

            assertThat(rules.expiresAt(seen)).isEqualTo(seen.plus(Duration.ofDays(90)));
        }
    }

    @Nested
    @DisplayName("a setting an operator got wrong")
    final class Wrong {

        @Test
        @DisplayName("refuses a plot marked before its owner has been warned")
        void refusesAWarningAfterTheMark() {
            assertThatThrownBy(
                            () -> new Dormancy(Duration.ofDays(90), Duration.ofDays(30), Duration.ofHours(24), false))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("before its owner has been warned");
        }

        @Test
        @DisplayName("refuses a length of absence that runs backwards")
        void refusesANegativeLength() {
            assertThatThrownBy(
                            () -> new Dormancy(Duration.ofDays(-1), Duration.ofDays(30), Duration.ofHours(24), false))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
