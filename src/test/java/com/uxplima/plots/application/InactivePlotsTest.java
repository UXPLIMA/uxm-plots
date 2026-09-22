package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.expiry.Dormancy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A marked plot is asked about again at the moment it is taken.
 *
 * <p>Requirement seventy eight says a plot whose owner has gone is marked and not taken, and that taking it
 * is somebody's decision. The decision is made from a list drawn earlier, and a release waits for its
 * picture to be written. In either gap the owner can log back in, and nothing asked again: a member of staff
 * working down the list released the plot of a player who had come home a minute before.
 */
final class InactivePlotsTest {

    private static final Instant NOW = Instant.parse("2026-09-22T12:00:00Z");
    private static final Dormancy RULES =
            new Dormancy(Duration.ofDays(30), Duration.ofDays(60), Duration.ofDays(1), false);

    private final UUID owner = UUID.randomUUID();
    private final PlotId id = PlotId.of("creative", 1, 2);
    private final FakePlotRepository plots = new FakePlotRepository();
    private final Map<UUID, Instant> seen = new HashMap<>();
    private Dormancy rules = RULES;

    private final InactivePlots inactive = new InactivePlots(
            plots, who -> seen.getOrDefault(who, Instant.EPOCH), () -> rules, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    @DisplayName("a plot whose owner is still away is still marked")
    void stillAway() {
        plots.given(Plot.claimedBy(id, owner, NOW.minus(Duration.ofDays(400))));
        seen.put(owner, NOW.minus(Duration.ofDays(90)));

        assertThat(inactive.stillExpired(id))
                .hasValueSatisfying(
                        dormant -> assertThat(dormant.plot().owner()).isEqualTo(owner));
    }

    @Test
    @DisplayName("a plot whose owner has come back since the list was drawn is not")
    void cameBack() {
        plots.given(Plot.claimedBy(id, owner, NOW.minus(Duration.ofDays(400))));
        seen.put(owner, NOW.minus(Duration.ofDays(90)));
        assertThat(inactive.expired()).hasSize(1);

        seen.put(owner, NOW.minus(Duration.ofMinutes(1)));

        assertThat(inactive.stillExpired(id))
                .describedAs("they logged in a minute ago, so the plot is theirs and nobody's decision")
                .isEmpty();
    }

    @Test
    @DisplayName("finds the plots somebody builds on whose owners are away, and none of their own")
    void buildingOnAnAbsentOwnersPlot() {
        UUID member = UUID.randomUUID();
        PlotId theirs = PlotId.of("creative", 5, 5);
        plots.given(Plot.claimedBy(id, owner, NOW.minus(Duration.ofDays(400)))
                .withMember(member, java.util.Set.of(com.uxplima.plots.domain.TrustGrade.BUILD)));
        plots.given(Plot.claimedBy(theirs, member, NOW.minus(Duration.ofDays(400))));
        seen.put(owner, NOW.minus(Duration.ofDays(45)));
        seen.put(member, NOW.minus(Duration.ofDays(200)));

        assertThat(inactive.buildingOn(member))
                .describedAs("the owner is away and the member builds there; the member's own plot is not this")
                .singleElement()
                .satisfies(dormant -> assertThat(dormant.plot().id()).isEqualTo(id));

        seen.put(owner, NOW.minus(Duration.ofDays(1)));
        assertThat(inactive.buildingOn(member)).isEmpty();
    }

    @Test
    @DisplayName("a plot that is not claimed any more is not marked")
    void goneIsNotMarked() {
        assertThat(inactive.stillExpired(id)).isEmpty();
    }

    @Test
    @DisplayName("nothing is marked on a server that marks nothing")
    void offMarksNothing() {
        plots.given(Plot.claimedBy(id, owner, NOW.minus(Duration.ofDays(400))));
        seen.put(owner, NOW.minus(Duration.ofDays(900)));
        rules = new Dormancy(Duration.ZERO, Duration.ZERO, Duration.ofDays(1), false);

        assertThat(inactive.stillExpired(id)).isEmpty();
    }
}
