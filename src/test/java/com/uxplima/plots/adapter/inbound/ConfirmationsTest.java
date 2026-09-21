package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Asking twice, and the window that stops a second thought from counting as agreement. */
final class ConfirmationsTest {

    private final UUID player = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final MovableClock clock = new MovableClock(Instant.parse("2026-09-21T12:00:00Z"));
    private final Confirmations confirmations = new Confirmations(clock);

    @Test
    @DisplayName("the first time asks and the second time agrees")
    void thesecondTimeAgrees() {
        assertThat(confirmations.confirmed(player, "reset")).isFalse();
        assertThat(confirmations.confirmed(player, "reset")).isTrue();
    }

    @Test
    @DisplayName("agreeing spends it, so a third time asks again")
    void agreeingSpendsIt() {
        confirmations.confirmed(player, "reset");
        confirmations.confirmed(player, "reset");

        assertThat(confirmations.confirmed(player, "reset")).isFalse();
    }

    @Test
    @DisplayName("a player who walked away is asked again rather than taken to have agreed")
    void thewindowRunsOut() {
        confirmations.confirmed(player, "reset");

        clock.advance(Duration.ofSeconds(16L));

        assertThat(confirmations.confirmed(player, "reset")).isFalse();
    }

    @Test
    @DisplayName("agreeing to one thing does not agree to another")
    void oneanswerIsOneThing() {
        confirmations.confirmed(player, "reset:creative:0;0");

        assertThat(confirmations.confirmed(player, "reset:creative:1;0")).isFalse();
    }

    @Test
    @DisplayName("one player's answer is not another's")
    void oneplayerIsNotAnother() {
        confirmations.confirmed(player, "reset");

        assertThat(confirmations.confirmed(other, "reset")).isFalse();
    }

    @Test
    @DisplayName("forgetting a player takes their answer with them")
    void forgettingTakesTheAnswer() {
        confirmations.confirmed(player, "reset");

        confirmations.forget(player);

        assertThat(confirmations.confirmed(player, "reset")).isFalse();
    }

    private static final class MovableClock extends Clock {

        private Instant now;

        MovableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration by) {
            now = now.plus(by);
        }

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
    }
}
