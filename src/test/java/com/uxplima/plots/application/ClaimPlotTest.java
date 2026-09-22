package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.VisitPolicy;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every way a claim can end. Four of them are refusals, and each refusal has to be its own answer: a
 * player standing on a road, a player at their limit and a player standing on somebody else's build all
 * need a different sentence, and one "cannot claim" for the three of them is what makes a plugin feel
 * broken.
 */
final class ClaimPlotTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");

    private final UUID player = UUID.randomUUID();
    private final UUID somebodyElse = UUID.randomUUID();
    private final FakePlotRepository plots = new FakePlotRepository();
    private final FakePlotLimits limits = new FakePlotLimits(0, 0);
    private final ClaimPlot claim =
            new ClaimPlot(new FakePlotWorlds("creative", "builders"), plots, limits, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    @DisplayName("an unclaimed plot in a plot world becomes theirs")
    void anUnclaimedPlotBecomesTheirs() {
        PlotId id = PlotId.of("creative", 2, 3);

        ClaimPlot.Outcome outcome = claim.run(player, id);

        assertThat(outcome).isInstanceOf(ClaimPlot.Outcome.Claimed.class);
        Plot claimed = ((ClaimPlot.Outcome.Claimed) outcome).plot();
        assertThat(claimed.owner()).isEqualTo(player);
        assertThat(claimed.id()).isEqualTo(id);
        assertThat(claimed.claimedAt()).isEqualTo(NOW);
        assertThat(claimed.displayName()).isEmpty();
        assertThat(plots.find(id)).contains(claimed);
    }

    @Test
    @DisplayName("a plot starts behind the gate its own world starts its plots behind")
    void aplotStartsBehindItsWorldsGate() {
        FakePlotWorlds worlds = new FakePlotWorlds("creative");
        worlds.given(Worlds.gated("staff", VisitPolicy.CLOSED));
        ClaimPlot gated = new ClaimPlot(worlds, plots, limits, Clock.fixed(NOW, ZoneOffset.UTC));

        // Requirement one: nothing about a world is global. A staff world wants nobody arriving
        // unannounced and a creative world wants the gallery working on the first day, and neither of
        // them is a setting the other has to live with.
        ClaimPlot.Outcome here = gated.run(player, PlotId.of("staff", 0, 0));
        ClaimPlot.Outcome there = gated.run(somebodyElse, PlotId.of("creative", 0, 0));

        assertThat(((ClaimPlot.Outcome.Claimed) here).plot().listing().policy()).isEqualTo(VisitPolicy.CLOSED);
        assertThat(((ClaimPlot.Outcome.Claimed) there).plot().listing().policy())
                .isEqualTo(VisitPolicy.OPEN);
    }

    @Test
    @DisplayName("a world that is not ours says so, rather than claiming a plot that does not exist")
    void aWorldThatIsNotOursSaysSo() {
        ClaimPlot.Outcome outcome = claim.run(player, PlotId.of("survival", 0, 0));

        assertThat(outcome).isEqualTo(new ClaimPlot.Outcome.NotAPlotWorld("survival"));
        assertThat(plots.writes).isZero();
    }

    @Test
    @DisplayName("a plot somebody already has names the owner, so the player knows whose it is")
    void aTakenPlotNamesItsOwner() {
        PlotId id = PlotId.of("creative", 1, 1);
        plots.given(Plot.claimedBy(id, somebodyElse, NOW));

        ClaimPlot.Outcome outcome = claim.run(player, id);

        assertThat(outcome).isInstanceOf(ClaimPlot.Outcome.AlreadyClaimed.class);
        assertThat(((ClaimPlot.Outcome.AlreadyClaimed) outcome).plot().owner()).isEqualTo(somebodyElse);
        assertThat(plots.writes).isZero();
    }

    @Test
    @DisplayName("the world's limit is counted in that world only")
    void theWorldLimitCountsThatWorld() {
        limits.perWorld = 1;
        plots.given(Plot.claimedBy(PlotId.of("creative", 0, 0), player, NOW));

        assertThat(claim.run(player, PlotId.of("creative", 1, 0)))
                .isEqualTo(new ClaimPlot.Outcome.WorldLimitReached("creative", 1));
        assertThat(claim.run(player, PlotId.of("builders", 0, 0))).isInstanceOf(ClaimPlot.Outcome.Claimed.class);
    }

    @Test
    @DisplayName("the limit across every world counts every world")
    void theTotalLimitCountsEverything() {
        limits.total = 2;
        plots.given(Plot.claimedBy(PlotId.of("creative", 0, 0), player, NOW));
        plots.given(Plot.claimedBy(PlotId.of("builders", 0, 0), player, NOW));

        assertThat(claim.run(player, PlotId.of("creative", 9, 9)))
                .isEqualTo(new ClaimPlot.Outcome.TotalLimitReached(2));
    }

    @Test
    @DisplayName("a limit of zero is no limit rather than none allowed")
    void zeroIsNoLimit() {
        limits.perWorld = 0;
        limits.total = 0;
        plots.given(Plot.claimedBy(PlotId.of("creative", 0, 0), player, NOW));
        plots.given(Plot.claimedBy(PlotId.of("creative", 1, 0), player, NOW));

        assertThat(claim.run(player, PlotId.of("creative", 2, 0))).isInstanceOf(ClaimPlot.Outcome.Claimed.class);
    }

    @Test
    @DisplayName("somebody else's plots do not count against this player's limit")
    void anotherPlayersPlotsDoNotCount() {
        limits.total = 1;
        plots.given(Plot.claimedBy(PlotId.of("creative", 0, 0), somebodyElse, NOW));

        assertThat(claim.run(player, PlotId.of("creative", 1, 0))).isInstanceOf(ClaimPlot.Outcome.Claimed.class);
    }

    @Test
    @DisplayName("a refusal writes nothing at all")
    void arefusalWritesNothing() {
        limits.total = 1;
        plots.given(Plot.claimedBy(PlotId.of("creative", 0, 0), player, NOW));

        claim.run(player, PlotId.of("creative", 1, 0));

        assertThat(plots.writes).isZero();
    }
}
