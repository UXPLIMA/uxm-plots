package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.world.PlotWalls;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.WorldLayer;
import com.uxplima.plots.domain.world.WorldLayers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Three layers and the nearest one wins, except a lock, which wins outright.
 *
 * <p>The point of storing only what somebody disagreed with is that an operator can change a world default
 * and have it reach every plot that never had an opinion. The tests below are that promise.
 */
final class PlotFlagsTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");

    private final Plot plot = Plot.claimedBy(PlotId.of("creative", 0, 0), UUID.randomUUID(), NOW);

    @Test
    @DisplayName("a flag nobody touched is what the flag ships as")
    void theShippedValueAnswersLast() {
        assertThat(PlotFlags.valueOf(PlotFlag.PVP, Optional.of(plot), world(Map.of(), Set.of())))
                .isEqualTo(PlotFlag.PVP.shippedDefault())
                .isFalse();
        assertThat(PlotFlags.valueOf(PlotFlag.REDSTONE, Optional.of(plot), world(Map.of(), Set.of())))
                .isTrue();
    }

    @Test
    @DisplayName("the world beats the shipped value")
    void theWorldBeatsTheShippedValue() {
        PlotWorldSpec survival = world(Map.of(PlotFlag.PVP, true), Set.of());

        assertThat(PlotFlags.valueOf(PlotFlag.PVP, Optional.of(plot), survival)).isTrue();
    }

    @Test
    @DisplayName("the plot beats the world")
    void theplotBeatsTheWorld() {
        PlotWorldSpec survival = world(Map.of(PlotFlag.PVP, true), Set.of());
        Plot peaceful = plot.withFlag(PlotFlag.PVP, false);

        assertThat(PlotFlags.valueOf(PlotFlag.PVP, Optional.of(peaceful), survival))
                .isFalse();
    }

    @Test
    @DisplayName("a lock beats the plot, so a rule the whole world follows cannot be turned off")
    void alockBeatsThePlot() {
        PlotWorldSpec locked = world(Map.of(PlotFlag.PVP, false), Set.of(PlotFlag.PVP));
        Plot wantsPvp = plot.withFlag(PlotFlag.PVP, true);

        assertThat(PlotFlags.valueOf(PlotFlag.PVP, Optional.of(wantsPvp), locked))
                .isFalse();
    }

    @Test
    @DisplayName("changing a world default reaches every plot that never disagreed with it")
    void aworldDefaultReachesEveryQuietPlot() {
        Plot quiet = plot;
        Plot loud = plot.withFlag(PlotFlag.MOB_SPAWNING, false);
        PlotWorldSpec withMobs = world(Map.of(PlotFlag.MOB_SPAWNING, true), Set.of());

        assertThat(PlotFlags.valueOf(PlotFlag.MOB_SPAWNING, Optional.of(quiet), withMobs))
                .isTrue();
        assertThat(PlotFlags.valueOf(PlotFlag.MOB_SPAWNING, Optional.of(loud), withMobs))
                .isFalse();
    }

    @Test
    @DisplayName("an unclaimed plot follows its world")
    void anUnclaimedPlotFollowsItsWorld() {
        PlotWorldSpec survival = world(Map.of(PlotFlag.PVP, true), Set.of());

        assertThat(PlotFlags.valueOf(PlotFlag.PVP, Optional.empty(), survival)).isTrue();
    }

    @Test
    @DisplayName("setting a flag back to nothing gives the world its say again")
    void clearingAFlagGivesTheWorldItsSay() {
        PlotWorldSpec survival = world(Map.of(PlotFlag.PVP, true), Set.of());
        Plot changed = plot.withFlag(PlotFlag.PVP, false).withFlag(PlotFlag.PVP, null);

        assertThat(changed.flag(PlotFlag.PVP)).isEmpty();
        assertThat(PlotFlags.valueOf(PlotFlag.PVP, Optional.of(changed), survival))
                .isTrue();
    }

    @Test
    @DisplayName("every flag has a key that reads back as itself")
    void everyKeyReadsBack() {
        for (PlotFlag flag : PlotFlag.values()) {
            assertThat(PlotFlag.parse(flag.key())).describedAs(flag.key()).contains(flag);
        }
        assertThat(PlotFlag.parse("PVP")).contains(PlotFlag.PVP);
        assertThat(PlotFlag.parse("fire_spread")).contains(PlotFlag.FIRE_SPREAD);
        assertThat(PlotFlag.parse("nonsense")).isEmpty();
    }

    @Test
    @DisplayName("no two flags share a key")
    void nokeyIsWrittenTwice() {
        Set<String> keys = new java.util.LinkedHashSet<>();
        for (PlotFlag flag : PlotFlag.values()) {
            assertThat(keys.add(flag.key())).describedAs(flag.key()).isTrue();
        }
    }

    private static PlotWorldSpec world(Map<PlotFlag, Boolean> defaults, Set<PlotFlag> locked) {
        return new PlotWorldSpec(
                "creative",
                PlotGrid.of(32, 4),
                new WorldLayers(-64, List.of(new WorldLayer("BEDROCK", 1), new WorldLayer("GRASS_BLOCK", 1))),
                new PlotWalls("SMOOTH_STONE", "STONE_SLAB", "BRICK_SLAB"),
                "SMOOTH_STONE_SLAB",
                "PLAINS",
                0,
                defaults,
                locked);
    }
}
