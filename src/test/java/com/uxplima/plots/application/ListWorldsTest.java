package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotGrid;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.PregenPlan;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The world list says, for each world the plugin runs, its shape and how many of its plots are claimed.
 */
final class ListWorldsTest {

    private static final Instant NOW = Instant.parse("2026-09-22T12:00:00Z");

    private final FakePlotRepository plots = new FakePlotRepository();

    private static PlotWorlds these(PlotWorldSpec... specs) {
        List<PlotWorldSpec> all = List.of(specs);
        return new PlotWorlds() {
            @Override
            public Optional<PlotWorldSpec> find(String world) {
                return all.stream().filter(spec -> spec.world().equals(world)).findFirst();
            }

            @Override
            public List<PlotWorldSpec> all() {
                return all;
            }
        };
    }

    @Test
    @DisplayName("each world with its plot and road size, its claimed count and whether it generates ahead")
    void everyWorldIsListed() {
        plots.given(Plot.claimedBy(PlotId.of("creative", 0, 0), UUID.randomUUID(), NOW));
        plots.given(Plot.claimedBy(PlotId.of("creative", 1, 0), UUID.randomUUID(), NOW));
        ListWorlds listing = new ListWorlds(
                these(
                        Worlds.of("creative", new PlotGrid(64, 7, 0, 0)),
                        Worlds.generatingAhead("big", new PregenPlan(10, 4, 18.0d))),
                plots);

        assertThat(listing.rows())
                .containsExactly(
                        new ListWorlds.Row("creative", 64, 7, 2, false),
                        new ListWorlds.Row(
                                "big",
                                Worlds.of("big").grid().plotSize(),
                                Worlds.of("big").grid().roadSize(),
                                0,
                                true));
    }

    @Test
    @DisplayName("a claim in a world the plugin does not run is not counted against any world it does")
    void aStrayClaimCountsNowhere() {
        plots.given(Plot.claimedBy(PlotId.of("gone", 0, 0), UUID.randomUUID(), NOW));

        assertThat(new ListWorlds(these(Worlds.of("creative")), plots).rows())
                .extracting(ListWorlds.Row::claimed)
                .containsExactly(0L);
    }
}
