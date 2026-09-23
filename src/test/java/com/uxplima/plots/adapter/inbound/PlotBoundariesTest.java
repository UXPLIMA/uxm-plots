package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.bukkit.Location;
import org.bukkit.World;

import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

/**
 * The rule behind every cross boundary protection: a change may not leave the plot it started in.
 *
 * <p>A plot of eight with a road of two, so plot (0, 0) runs from 0 to 7, the road is 8 and 9, and plot
 * (1, 0) starts at 10.
 */
final class PlotBoundariesTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private ServerMock server;
    private World creative;
    private World survival;
    private PlotBoundaries boundaries;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        creative = server.addSimpleWorld("creative");
        survival = server.addSimpleWorld("survival");
        boundaries = new PlotBoundaries(new PlotLocations(new OneWorld()));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("inside one plot is not a crossing")
    void insideOnePlotIsNotACrossing() {
        assertThat(boundaries.crosses(at(creative, 1, 1), at(creative, 6, 6))).isFalse();
    }

    @Test
    @DisplayName("from one plot to the next is a crossing")
    void toTheNextPlotIsACrossing() {
        assertThat(boundaries.crosses(at(creative, 7, 3), at(creative, 10, 3))).isTrue();
    }

    @Test
    @DisplayName("from a plot onto the road is a crossing, because a road belongs to nobody")
    void ontoTheRoadIsACrossing() {
        assertThat(boundaries.crosses(at(creative, 7, 3), at(creative, 8, 3))).isTrue();
    }

    @Test
    @DisplayName("from the road onto a plot is a crossing as well")
    void offTheRoadIsACrossing() {
        assertThat(boundaries.crosses(at(creative, 8, 3), at(creative, 7, 3))).isTrue();
    }

    @Test
    @DisplayName("along the road is still a crossing, so a road never fills with lava")
    void alongTheRoadIsACrossing() {
        assertThat(boundaries.crosses(at(creative, 8, 3), at(creative, 9, 3))).isTrue();
    }

    @Test
    @DisplayName("a world this plugin does not run is never a crossing")
    void anotherWorldIsNeverACrossing() {
        assertThat(boundaries.crosses(at(survival, 0, 0), at(survival, 1000, 1000)))
                .isFalse();
        assertThat(boundaries.inAPlotWorld(at(survival, 0, 0))).isFalse();
        assertThat(boundaries.inAPlotWorld(at(creative, 0, 0))).isTrue();
    }

    @Test
    @DisplayName("height does not matter, because a plot owns its whole column")
    void heightDoesNotMatter() {
        assertThat(boundaries.crosses(new Location(creative, 1, 10, 1), new Location(creative, 6, 200, 6)))
                .isFalse();
    }

    @Test
    @DisplayName("across the opened road of a merged build is not a crossing, and the road is the build's")
    void aMergedBuildIsOnePlot() {
        PlotId west = PlotId.of("creative", 0, 0);
        PlotId east = PlotId.of("creative", 1, 0);
        PlotLocations merged = new PlotLocations(
                new OneWorld(), (one, other) -> Set.of(west, east).containsAll(Set.of(one, other)));
        PlotBoundaries withAMerge = new PlotBoundaries(merged);

        assertThat(withAMerge.crosses(at(creative, 7, 3), at(creative, 10, 3)))
                .describedAs("water poured on one side of a merged build flows to the other")
                .isFalse();
        assertThat(merged.plotAt(at(creative, 8, 3)))
                .describedAs("the strip the merge opened is the build's ground, not a road anybody may use")
                .contains(west);
        assertThat(merged.plotAt(at(creative, 8, 12)))
                .describedAs("the road beside a plot the merge does not hold is still a road")
                .isEmpty();
        assertThat(merged.plotAt(at(creative, 8, 8)))
                .describedAs("a crossing is the build's only when all four plots round it are")
                .isEmpty();
    }

    private static Location at(World world, int x, int z) {
        return new Location(world, x, 64, z);
    }

    private static final class OneWorld implements PlotWorlds {

        @Override
        public Optional<PlotWorldSpec> find(String world) {
            return SPEC.world().equals(world) ? Optional.of(SPEC) : Optional.empty();
        }

        @Override
        public List<PlotWorldSpec> all() {
            return List.of(SPEC);
        }
    }
}
