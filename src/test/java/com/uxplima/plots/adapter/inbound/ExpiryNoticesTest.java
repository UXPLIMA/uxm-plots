package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.uxplima.plots.application.InactivePlots;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.expiry.Dormancy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Telling somebody their plots are running out of time.
 *
 * <p>Requirement seventy seven had everything but a caller. The rules were written, the three states were
 * written, the query was written and tested, and both lines a player reads were written in both languages.
 * Nothing called any of it, and a player came back after three months to plots on the staff's inactive list
 * having never been told a thing.
 *
 * <p>The three rules below are the ones a person would get wrong, so they are here rather than inside a
 * method nothing can reach.
 */
final class ExpiryNoticesTest {

    private static final Instant NOON = Instant.parse("2026-09-22T12:00:00Z");
    private static final Dormancy RULES =
            new Dormancy(Duration.ofDays(30), Duration.ofDays(90), Duration.ofHours(24), false);

    private static InactivePlots.Dormant dormant(int plot, Dormancy.State state, Instant seen) {
        return new InactivePlots.Dormant(
                Plot.claimedBy(PlotId.of("creative", plot, 0), UUID.randomUUID(), Instant.EPOCH), state, seen);
    }

    @Test
    @DisplayName("a plot already on the staff's list is counted apart from one that is only warned")
    void markedIsCountedApart() {
        List<InactivePlots.Dormant> waiting = List.of(
                dormant(0, Dormancy.State.EXPIRED, NOON.minus(Duration.ofDays(100))),
                dormant(1, Dormancy.State.WARNED, NOON.minus(Duration.ofDays(40))));

        assertThat(ExpiryNotices.markedIn(waiting))
                .describedAs("somebody with one plot already marked and another a week off it has one"
                        + " thing to do about the first, and a line about the second would read as the"
                        + " whole answer")
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("the days are the nearest plot's, not the furthest and not the total")
    void thedaysAreTheNearest() {
        List<InactivePlots.Dormant> waiting = List.of(
                dormant(0, Dormancy.State.WARNED, NOON.minus(Duration.ofDays(40))),
                dormant(1, Dormancy.State.WARNED, NOON.minus(Duration.ofDays(80))));

        assertThat(ExpiryNotices.daysLeft(waiting, RULES, NOON))
                .describedAs("ninety days from eighty days ago is ten. Told fifty, they come back in a"
                        + " month to find the other one gone")
                .isEqualTo(10L);
    }

    @Test
    @DisplayName("a plot with hours left is a day, never nothing")
    void alwaysAtLeastOneDay() {
        List<InactivePlots.Dormant> waiting = List.of(dormant(
                0, Dormancy.State.WARNED, NOON.minus(Duration.ofDays(90)).plus(Duration.ofHours(6))));

        assertThat(ExpiryNotices.daysLeft(waiting, RULES, NOON))
                .describedAs("told they have zero days, somebody reads it as already gone and does not"
                        + " bother, which is the opposite of what a warning is for")
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("somebody who has never been told is due at once, and then not again until the schedule")
    void thescheduleIsASchedule() {
        assertThat(ExpiryNotices.dueAgain(null, Duration.ofHours(24), NOON))
                .describedAs("the first time is the login, and a player who logs in to silence has not"
                        + " been warned at all")
                .isTrue();
        assertThat(ExpiryNotices.dueAgain(NOON, Duration.ofHours(24), NOON.plus(Duration.ofHours(23))))
                .isFalse();
        assertThat(ExpiryNotices.dueAgain(NOON, Duration.ofHours(24), NOON.plus(Duration.ofHours(24))))
                .describedAs(
                        "a warning nobody repeats is a warning somebody read while running away from" + " a creeper")
                .isTrue();
    }
}
