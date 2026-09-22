package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What each plot has won, walked once and then read.
 *
 * <p>The walk is the cheap half. The expensive half is the one this exists to stop: the archive is every
 * build every contest has ever kept and nothing deletes from it, so a hologram line that asked it a
 * question would walk the whole of that for every plot near every player, several times a second.
 */
final class PlotHonoursTest {

    private static final PlotId CATHEDRAL = PlotId.of("creative", 0, 0);

    private static final PlotId BRIDGE = PlotId.of("creative", 1, 0);

    private static PlotHonours honours(List<Integer> points, ArchivedBuild... archive) {
        PlotHonours built = new PlotHonours(() -> List.of(archive), () -> points);
        built.rebuild();
        return built;
    }

    private static ArchivedBuild won(PlotId plot, int place) {
        return new ArchivedBuild(
                "autumn",
                "Autumn",
                place,
                plot,
                Set.of(UUID.randomUUID()),
                null,
                1.0d,
                Instant.EPOCH,
                "autumn-" + place + ".snapshot");
    }

    @Test
    @DisplayName("a plot that has won nothing has won nothing, and it is almost every plot")
    void nothingWonIsNothing() {
        PlotHonours honours = honours(List.of(5, 3, 2));

        assertThat(honours.of(CATHEDRAL)).isEqualTo(PlotHonours.Honour.NONE);
        assertThat(honours.of(CATHEDRAL).any()).isFalse();
        assertThat(honours.honoured()).isZero();
    }

    @Test
    @DisplayName("places are counted, the best is kept, and the points are the operator's")
    void placesAreCounted() {
        PlotHonours honours = honours(List.of(5, 3, 2), won(CATHEDRAL, 2), won(CATHEDRAL, 1), won(BRIDGE, 3));

        assertThat(honours.of(CATHEDRAL)).isEqualTo(new PlotHonours.Honour(2, 1, 8));
        assertThat(honours.of(BRIDGE)).isEqualTo(new PlotHonours.Honour(1, 3, 2));
        assertThat(honours.honoured()).isEqualTo(2);
    }

    @Test
    @DisplayName("a place the operator did not price is not an honour")
    void anunpricedPlaceIsNotAnHonour() {
        PlotHonours honours = honours(List.of(5, 3, 2), won(CATHEDRAL, 9));

        assertThat(honours.of(CATHEDRAL))
                .describedAs("entering is not an honour, and a plot that has entered forty contests and"
                        + " placed in none has won nothing")
                .isEqualTo(PlotHonours.Honour.NONE);
    }

    @Test
    @DisplayName("an operator who prices nothing has a board and a hologram line that say nothing")
    void pricingNothingHonoursNobody() {
        PlotHonours honours = honours(List.of(), won(CATHEDRAL, 1));

        assertThat(honours.of(CATHEDRAL)).isEqualTo(PlotHonours.Honour.NONE);
    }

    @Test
    @DisplayName("a rebuild replaces the whole answer rather than adding to it")
    void arebuildReplaces() {
        PlotHonours honours = new PlotHonours(() -> List.of(won(CATHEDRAL, 1)), () -> List.of(5, 3, 2));
        honours.rebuild();
        honours.rebuild();

        assertThat(honours.of(CATHEDRAL))
                .describedAs("a walk that added to the last one would double every plot's honours every"
                        + " time the timer fired")
                .isEqualTo(new PlotHonours.Honour(1, 1, 5));
    }
}
