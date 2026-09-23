package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The timer that photographs plots by itself.
 *
 * <p>The three refusals are what this is for. A plot nobody holds is ground the generator can make again.
 * A world that has gone is a world with no blocks to read. A server whose operator switched the timer off
 * gets nothing at all, and its set of waiting plots is dropped rather than kept for a day that may never
 * come.
 *
 * <p>All three drop the plot rather than putting it back, which is the case worth stating: a plot that
 * cannot be photographed and stays in the set is a plot the sweep tries again on every single sweep for as
 * long as the server runs.
 */
final class ScheduledSnapshotsTest {

    private static final PlotId ONE = PlotId.of("creative", 0, 0);
    private static final PlotId TWO = PlotId.of("creative", 1, 0);
    private static final PlotId GONE = PlotId.of("nowhere", 0, 0);

    private final These plots = new These();
    private final List<PlotId> photographed = new ArrayList<>();

    private PluginSettings.Scheduled rules = new PluginSettings.Scheduled(Duration.ofMinutes(10L), 10);

    private final ChangedPlots changed = new ChangedPlots(() -> rules.on());

    private final ScheduledSnapshots sweeping =
            new ScheduledSnapshots(changed, plots, worlds(), (plot, world) -> photographed.add(plot), () -> rules);

    /** One world called creative, so a plot in any other is a plot whose world has gone. */
    private static PlotWorlds worlds() {
        PlotWorldSpec creative = Worlds.small("creative");
        return new PlotWorlds() {

            @Override
            public Optional<PlotWorldSpec> find(String world) {
                return world.equals("creative") ? Optional.of(creative) : Optional.empty();
            }

            @Override
            public List<PlotWorldSpec> all() {
                return List.of(creative);
            }
        };
    }

    private void claimed(PlotId plot) {
        plots.given(Plot.claimedBy(plot, UUID.randomUUID(), Instant.EPOCH));
    }

    @Test
    @DisplayName("photographs the plots somebody built on")
    void itphotographsWhatChanged() {
        claimed(ONE);
        claimed(TWO);
        changed.changed(ONE);
        changed.changed(TWO);

        assertThat(sweeping.sweep()).isEqualTo(2);
        assertThat(photographed).containsExactlyInAnyOrder(ONE, TWO);
    }

    @Test
    @DisplayName("two squares of one merged build built on in one sweep are one picture of the build")
    void aMergeIsPhotographedOnce() {
        claimed(ONE);
        plots.merged.put(TWO, ONE);
        changed.changed(ONE);
        changed.changed(TWO);

        assertThat(sweeping.sweep()).isEqualTo(1);
        assertThat(photographed)
                .describedAs("a picture of a plot is its whole build, so a second would be the same picture again")
                .containsExactly(ONE);
    }

    @Test
    @DisplayName("leaves a plot nobody holds alone")
    void anunclaimedPlotIsLeft() {
        changed.changed(ONE);

        assertThat(sweeping.sweep()).isZero();
        assertThat(photographed)
                .describedAs("ground nobody holds is ground the generator can make again, and a picture"
                        + " of it is a file nobody will ever read")
                .isEmpty();
        assertThat(changed.waiting())
                .describedAs("and it is dropped rather than put back, or the sweep tries it again on"
                        + " every sweep for as long as the server runs")
                .isZero();
    }

    @Test
    @DisplayName("leaves a plot whose world has gone alone")
    void amissingWorldIsLeft() {
        claimed(GONE);
        changed.changed(GONE);

        assertThat(sweeping.sweep()).isZero();
        assertThat(photographed).isEmpty();
        assertThat(changed.waiting()).isZero();
    }

    @Test
    @DisplayName("takes at most the operator's number in one sweep")
    void itstopsAtTheOperatorsNumber() {
        rules = new PluginSettings.Scheduled(Duration.ofMinutes(10L), 1);
        claimed(ONE);
        claimed(TWO);
        changed.changed(ONE);
        changed.changed(TWO);

        assertThat(sweeping.sweep())
                .describedAs("two hundred plots built on in ten minutes would otherwise queue two hundred"
                        + " full plot reads at once")
                .isEqualTo(1);
        assertThat(changed.waiting()).isEqualTo(1);
    }

    @Test
    @DisplayName("switched off, it photographs nothing and lets go of what was waiting")
    void switchedOffItDoesNothing() {
        claimed(ONE);
        changed.changed(ONE);
        rules = PluginSettings.Scheduled.OFF;

        assertThat(sweeping.sweep()).isZero();
        assertThat(photographed).isEmpty();
        assertThat(changed.waiting())
                .describedAs("an operator who switched it off between sweeps leaves a set nobody will" + " ever drain")
                .isZero();
    }

    /** The plots this server has. */
    private static final class These implements PlotRepository {

        private final Map<PlotId, Plot> claimed = new HashMap<>();

        void given(Plot plot) {
            claimed.put(plot.id(), plot);
        }

        /** Squares merged into a root, which answer with the root's plot as the merged view does. */
        private final Map<PlotId, PlotId> merged = new HashMap<>();

        @Override
        public Optional<Plot> find(PlotId id) {
            return Optional.ofNullable(claimed.get(merged.getOrDefault(id, id)));
        }

        @Override
        public void save(Plot plot) {
            claimed.put(plot.id(), plot);
        }

        @Override
        public void delete(PlotId id) {
            claimed.remove(id);
        }

        @Override
        public java.util.List<com.uxplima.plots.domain.Plot> named(String name) {

            return java.util.List.of();
        }

        @Override
        public List<Plot> all() {
            return List.copyOf(claimed.values());
        }

        @Override
        public List<Plot> ownedBy(UUID player) {
            return claimed.values().stream()
                    .filter(plot -> plot.isOwner(player))
                    .toList();
        }

        @Override
        public int countEverywhere(UUID player) {
            return ownedBy(player).size();
        }

        @Override
        public int countIn(UUID player, String world) {
            return (int) ownedBy(player).stream()
                    .filter(plot -> plot.id().world().equals(world))
                    .count();
        }
    }
}
