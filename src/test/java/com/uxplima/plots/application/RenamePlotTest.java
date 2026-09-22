package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A build named for the first time says so, because that is the builder saying it is finished.
 *
 * <p>Requirement forty five tells a builder's followers when a new build is published, and publishing was
 * only a plot coming out of hiding. A plot is visible from the day it is claimed, so hardly a build was ever
 * announced. The first name is the moment the milestone's own words describe.
 */
final class RenamePlotTest {

    private final UUID owner = UUID.randomUUID();
    private final PlotId id = PlotId.of("creative", 1, 2);
    private final FakePlotRepository plots = new FakePlotRepository();
    private final RenamePlot rename = new RenamePlot(plots);

    @Test
    @DisplayName("a first name is a first name, and a second one is only a rename")
    void onlyTheFirstNameCounts() {
        plots.given(Plot.claimedBy(id, owner, Instant.EPOCH));

        assertThat(rename.run(owner, id, PlotName.of("Lighthouse", 32)))
                .isEqualTo(new RenamePlot.Outcome.Renamed(plots.find(id).orElseThrow(), true));
        assertThat(rename.run(owner, id, PlotName.of("The Lighthouse", 32)))
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.type(RenamePlot.Outcome.Renamed.class))
                .satisfies(renamed -> assertThat(renamed.firstName()).isFalse());
    }

    @Test
    @DisplayName("taking a name off is not a publication")
    void takingItOffIsNot() {
        plots.given(Plot.claimedBy(id, owner, Instant.EPOCH));
        rename.run(owner, id, PlotName.of("Lighthouse", 32));

        assertThat(rename.run(owner, id, null))
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.type(RenamePlot.Outcome.Renamed.class))
                .satisfies(renamed -> assertThat(renamed.firstName()).isFalse());
    }
}
