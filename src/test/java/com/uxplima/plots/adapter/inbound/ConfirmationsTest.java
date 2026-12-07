package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class ConfirmationsTest {

    private final UUID player = UUID.randomUUID();

    @Test
    void theFirstAskIsNotAnAnswer() {
        Confirmations confirmations = new Confirmations(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

        assertThat(confirmations.confirmed(player, "reset:1")).isFalse();
        assertThat(confirmations.confirmed(player, "reset:1")).isTrue();
    }

    @Test
    void anAnswerGivenInAWindowCountsAsTheFirstAsk() {
        Confirmations confirmations = new Confirmations(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

        confirmations.answered(player, "clear:1");

        assertThat(confirmations.confirmed(player, "clear:1")).isTrue();
        assertThat(confirmations.confirmed(player, "abandon:1")).isFalse();
    }

    @Test
    void anOldAnswerHasLapsed() {
        Confirmations before = new Confirmations(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        before.answered(player, "clear:1");
        Confirmations later = new Confirmations(Clock.fixed(Instant.EPOCH.plusSeconds(60L), ZoneOffset.UTC));

        assertThat(later.confirmed(player, "clear:1")).isFalse();
    }
}
