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

    /**
     * A player arriving is told what their time away did.
     *
     * <p>The server answers anybody online as seen this instant, and the join comes after they are online. So
     * the login warning read every plot of theirs as active and never said a word: a player back after two
     * months heard nothing. The fixture holds that rule: {@code InactivePlots} reads an online player as seen
     * now, and only the pre login knows when they were really last here.
     */
    @org.junit.jupiter.api.Nested
    @DisplayName("a player arriving")
    final class Arriving {

        private final java.util.Map<UUID, Instant> stored = new java.util.HashMap<>();

        /** When an owner who is not online was last seen, which is what the server keeps for them. */
        private final java.util.Map<UUID, Instant> owners = new java.util.HashMap<>();

        private final java.util.Map<PlotId, Plot> rows = new java.util.LinkedHashMap<>();
        private org.mockbukkit.mockbukkit.entity.PlayerMock player;
        private ExpiryNotices notices;

        @org.junit.jupiter.api.BeforeEach
        void setUp() {
            org.mockbukkit.mockbukkit.ServerMock server = org.mockbukkit.mockbukkit.MockBukkit.mock();
            player = server.addPlayer();
            PlotId home = PlotId.of("creative", 1, 1);
            rows.put(home, Plot.claimedBy(home, player.getUniqueId(), Instant.EPOCH));
            java.time.Clock clock = java.time.Clock.fixed(NOON, java.time.ZoneOffset.UTC);
            InactivePlots inactive =
                    new InactivePlots(plots(), who -> owners.getOrDefault(who, NOON), () -> RULES, clock);
            notices = new ExpiryNotices(
                    inactive,
                    server,
                    new com.uxplima.uxmlib.text.message.Messages(
                            com.uxplima.uxmlib.text.message.MessageCatalogLoader.fromNodes(
                                    java.util.Map.of(), java.util.Locale.ENGLISH),
                            com.uxplima.uxmlib.text.message.LocaleSource.ofDefault(java.util.Locale.ENGLISH)),
                    () -> RULES,
                    new com.uxplima.plots.testing.DirectScheduler(),
                    clock,
                    who -> stored.getOrDefault(who, NOON));
        }

        @org.junit.jupiter.api.AfterEach
        void tearDown() {
            org.mockbukkit.mockbukkit.MockBukkit.unmock();
        }

        @Test
        @DisplayName("is told, when they were away long enough to be warned")
        void awayLongEnoughIsTold() {
            stored.put(player.getUniqueId(), NOON.minus(Duration.ofDays(45)));

            notices.remember(player.getUniqueId());
            notices.arrived(player);

            assertThat(player.nextComponentMessage())
                    .describedAs("forty five days away is past the thirty day warning, and they hear it")
                    .isNotNull();
        }

        @Test
        @DisplayName("builds on an absent owner's plot and hears it on the schedule, not every sweep")
        void aMemberIsToldOnTheSchedule() {
            UUID away = UUID.randomUUID();
            PlotId theirs = PlotId.of("creative", 2, 2);
            rows.put(
                    theirs,
                    Plot.claimedBy(theirs, away, Instant.EPOCH)
                            .withMember(
                                    player.getUniqueId(), java.util.Set.of(com.uxplima.plots.domain.TrustGrade.BUILD)));
            owners.put(away, NOON.minus(Duration.ofDays(45)));

            notices.sweep();
            assertThat(player.nextComponentMessage())
                    .describedAs("the owner has been gone forty five days and this player builds there")
                    .isNotNull();

            notices.sweep();
            assertThat(player.nextComponentMessage())
                    .describedAs("told once, and not again until the operator's interval has passed")
                    .isNull();
        }

        @Test
        @DisplayName("is told nothing when they were not away long")
        void notAwayIsNotTold() {
            stored.put(player.getUniqueId(), NOON.minus(Duration.ofDays(2)));

            notices.remember(player.getUniqueId());
            notices.arrived(player);

            assertThat(player.nextComponentMessage()).isNull();
        }

        private com.uxplima.plots.application.port.PlotRepository plots() {
            return new com.uxplima.plots.application.port.PlotRepository() {
                @Override
                public java.util.Optional<Plot> find(PlotId id) {
                    return java.util.Optional.ofNullable(rows.get(id));
                }

                @Override
                public List<Plot> named(String name) {
                    return List.of();
                }

                @Override
                public List<Plot> all() {
                    return List.copyOf(rows.values());
                }

                @Override
                public List<Plot> ownedBy(UUID ownerId) {
                    return rows.values().stream()
                            .filter(plot -> plot.isOwner(ownerId))
                            .toList();
                }

                @Override
                public int countIn(UUID ownerId, String world) {
                    return 0;
                }

                @Override
                public int countEverywhere(UUID ownerId) {
                    return 0;
                }

                @Override
                public void save(Plot plot) {
                    rows.put(plot.id(), plot);
                }

                @Override
                public void delete(PlotId id) {
                    rows.remove(id);
                }
            };
        }
    }
}
