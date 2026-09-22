package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.VisitRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Three rules keep the number worth reading: stay a while, count once per cooldown, and never count the
 * people who build there. Without them it is a number a plot's owner can raise by pacing.
 */
final class VisitCounterTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");
    private static final PlotId PLOT = PlotId.of("creative", 0, 0);

    private final UUID owner = UUID.randomUUID();
    private final UUID builder = UUID.randomUUID();
    private final UUID guest = UUID.randomUUID();

    private final MovableClock clock = new MovableClock(NOW);
    private final FakePresence presence = new FakePresence();
    private final FakePlots plots = new FakePlots();
    private final FakeVisits visits = new FakeVisits();
    private PluginSettings.VisitRules rules =
            new PluginSettings.VisitRules(Duration.ofSeconds(15L), Duration.ofHours(1L), Duration.ofSeconds(10L));
    private final VisitCounter counter = new VisitCounter(presence, plots, visits, () -> rules, clock);

    private void givenAPlot() {
        plots.given(Plot.claimedBy(PLOT, owner, NOW).withMember(builder, Set.of(TrustGrade.BUILD)));
    }

    @Test
    @DisplayName("a guest who stayed long enough is counted once")
    void aguestIsCounted() {
        givenAPlot();
        presence.standing(guest, PLOT, 20L);

        counter.sweep();

        assertThat(visits.visitorsOf(PLOT)).isEqualTo(1);
    }

    @Test
    @DisplayName("somebody cutting a corner is not a visit")
    void acornerIsNotAVisit() {
        givenAPlot();
        presence.standing(guest, PLOT, 3L);

        counter.sweep();

        assertThat(visits.visitorsOf(PLOT)).isZero();
    }

    @Test
    @DisplayName("the same guest standing there is not counted again and again")
    void thesameGuestIsCountedOnce() {
        givenAPlot();
        presence.standing(guest, PLOT, 20L);

        counter.sweep();
        counter.sweep();
        counter.sweep();

        assertThat(visits.written).isEqualTo(1);
    }

    @Test
    @DisplayName("the same guest counts again after the cooldown")
    void theyCountAgainLater() {
        givenAPlot();
        presence.standing(guest, PLOT, 20L);
        counter.sweep();

        clock.advance(Duration.ofHours(2L));
        counter.sweep();

        assertThat(visits.written).isEqualTo(2);
        assertThat(visits.visitorsOf(PLOT)).isEqualTo(1);
    }

    @Test
    @DisplayName("the owner pacing their own plot is not a visit")
    void theOwnerIsNotAVisitor() {
        givenAPlot();
        presence.standing(owner, PLOT, 600L);

        counter.sweep();

        assertThat(visits.visitorsOf(PLOT)).isZero();
    }

    @Test
    @DisplayName("somebody who builds there is not a visitor either")
    void abuilderIsNotAVisitor() {
        givenAPlot();
        presence.standing(builder, PLOT, 600L);

        counter.sweep();

        assertThat(visits.visitorsOf(PLOT)).isZero();
    }

    @Test
    @DisplayName("a plot nobody owns collects no visits")
    void anUnclaimedPlotCollectsNothing() {
        presence.standing(guest, PLOT, 600L);

        counter.sweep();

        assertThat(visits.visitorsOf(PLOT)).isZero();
    }

    @Test
    @DisplayName("two different guests are two visitors")
    void twoguestsAreTwo() {
        givenAPlot();
        presence.standing(guest, PLOT, 20L);
        presence.standing(UUID.randomUUID(), PLOT, 20L);

        counter.sweep();

        assertThat(visits.visitorsOf(PLOT)).isEqualTo(2);
    }

    /** Presence a test sets by hand. */
    private static final class FakePresence implements Standing {

        private final Map<UUID, PlotId> where = new LinkedHashMap<>();
        private final Map<UUID, Long> seconds = new LinkedHashMap<>();

        void standing(UUID player, PlotId plot, long forSeconds) {
            where.put(player, plot);
            seconds.put(player, forSeconds);
        }

        @Override
        public long secondsIn(UUID player, PlotId plot) {
            return plot.equals(where.get(player)) ? seconds.getOrDefault(player, 0L) : 0L;
        }

        @Override
        public Map<UUID, PlotId> everyone() {
            return Map.copyOf(where);
        }

        @Override
        public java.util.Optional<PlotId> at(UUID player) {
            return java.util.Optional.ofNullable(where.get(player));
        }
    }

    private static final class FakePlots implements PlotRepository {

        private final Map<PlotId, Plot> rows = new LinkedHashMap<>();

        void given(Plot plot) {
            rows.put(plot.id(), plot);
        }

        @Override
        public Optional<Plot> find(PlotId id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public java.util.List<com.uxplima.plots.domain.Plot> named(String name) {

            return java.util.List.of();
        }

        @Override
        public List<Plot> all() {
            return List.copyOf(rows.values());
        }

        @Override
        public List<Plot> ownedBy(UUID ownerId) {
            return List.of();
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
    }

    private static final class FakeVisits implements VisitRepository {

        private final Map<String, Instant> rows = new LinkedHashMap<>();
        private int written;

        @Override
        public void record(PlotId plot, UUID visitor, Instant when) {
            written++;
            rows.put(plot + "|" + visitor, when);
        }

        @Override
        public java.util.List<java.time.Instant> lastVisitsTo(PlotId plot) {

            return java.util.List.of();
        }

        @Override
        public int visitorsOf(PlotId plot) {
            List<String> found = new ArrayList<>();
            for (String key : rows.keySet()) {
                if (key.startsWith(plot + "|")) {
                    found.add(key);
                }
            }
            return found.size();
        }

        @Override
        public Optional<Instant> lastVisit(PlotId plot, UUID visitor) {
            return Optional.ofNullable(rows.get(plot + "|" + visitor));
        }

        @Override
        public void forget(PlotId plot) {
            rows.keySet().removeIf(key -> key.startsWith(plot + "|"));
        }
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
