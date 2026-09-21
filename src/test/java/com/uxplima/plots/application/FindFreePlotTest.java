package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The search decides which plot a new player is handed, which decides what the world looks like after a
 * year. Handing out the next index in a counter builds a crowded corner; walking outward from where they
 * stand builds a town.
 */
final class FindFreePlotTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");

    private final UUID somebody = UUID.randomUUID();
    private final FakePlotRepository plots = new FakePlotRepository();
    private final FindFreePlot search = new FindFreePlot(plots);

    @Test
    @DisplayName("the plot they are standing on, when nobody has it")
    void theOneTheyAreStandingOn() {
        assertThat(search.nearest("creative", new PlotCoordinates(4, 4), 8)).contains(PlotId.of("creative", 4, 4));
    }

    @Test
    @DisplayName("a neighbour, when the one under them is taken")
    void aNeighbourWhenTheirsIsTaken() {
        take("creative", 0, 0);

        Optional<PlotId> found = search.nearest("creative", new PlotCoordinates(0, 0), 8);

        assertThat(found).isPresent();
        assertThat(found.orElseThrow().coordinates().distanceTo(new PlotCoordinates(0, 0)))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("the ring closest to them, and not the first free index anywhere")
    void theNearestRingWins() {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                take("creative", x, z);
            }
        }

        PlotId found = search.nearest("creative", new PlotCoordinates(0, 0), 8).orElseThrow();

        assertThat(Math.max(Math.abs(found.x()), Math.abs(found.z()))).isEqualTo(2);
    }

    @Test
    @DisplayName("a plot taken in another world does not block this one")
    void anotherWorldDoesNotBlockThisOne() {
        take("builders", 0, 0);

        assertThat(search.nearest("creative", new PlotCoordinates(0, 0), 2)).contains(PlotId.of("creative", 0, 0));
    }

    @Test
    @DisplayName("a search that finds nothing answers empty rather than running on")
    void anExhaustedSearchAnswersEmpty() {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                take("creative", x, z);
            }
        }

        assertThat(search.nearest("creative", new PlotCoordinates(0, 0), 1)).isEmpty();
    }

    @Test
    @DisplayName("a search of no rings looks only where they stand")
    void zeroRingsLooksOnlyThere() {
        assertThat(search.nearest("creative", new PlotCoordinates(7, 7), 0)).contains(PlotId.of("creative", 7, 7));
        take("creative", 7, 7);
        assertThat(search.nearest("creative", new PlotCoordinates(7, 7), 0)).isEmpty();
    }

    @Test
    @DisplayName("the same question from the same place gives the same answer twice")
    void theanswerIsStable() {
        take("creative", 0, 0);

        assertThat(search.nearest("creative", new PlotCoordinates(0, 0), 4))
                .isEqualTo(search.nearest("creative", new PlotCoordinates(0, 0), 4));
    }

    @Test
    @DisplayName("a search of a negative number of rings is refused rather than read as none")
    void anegativeSearchIsRefused() {
        assertThatThrownBy(() -> search.nearest("creative", new PlotCoordinates(0, 0), -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private void take(String world, int x, int z) {
        plots.given(Plot.claimedBy(PlotId.of(world, x, z), somebody, NOW));
    }
}
