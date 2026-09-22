package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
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

    /**
     * A server where no level has unlocked anything, which is every server until an operator writes one.
     *
     * <p>A method rather than a constant, because a saved lambda is a thing the analyser reads as wanting
     * to be one. It reads the same at the call site and that is the whole of what it is for.
     */
    private static boolean nothingUnlocked(PlotId which, PlotFlag flag) {
        return false;
    }

    @Test
    @DisplayName("a flag nobody touched is what the flag ships as")
    void theShippedValueAnswersLast() {
        assertThat(PlotFlags.valueOf(
                        PlotFlag.PVP, Optional.of(plot), world(Map.of(), Set.of()), PlotFlagsTest::nothingUnlocked))
                .isEqualTo(PlotFlag.PVP.shippedDefault())
                .isFalse();
        assertThat(PlotFlags.valueOf(
                        PlotFlag.REDSTONE,
                        Optional.of(plot),
                        world(Map.of(), Set.of()),
                        PlotFlagsTest::nothingUnlocked))
                .isTrue();
    }

    @Test
    @DisplayName("the world beats the shipped value")
    void theWorldBeatsTheShippedValue() {
        PlotWorldSpec survival = world(Map.of(PlotFlag.PVP, true), Set.of());

        assertThat(PlotFlags.valueOf(PlotFlag.PVP, Optional.of(plot), survival, PlotFlagsTest::nothingUnlocked))
                .isTrue();
    }

    @Test
    @DisplayName("the plot beats the world")
    void theplotBeatsTheWorld() {
        PlotWorldSpec survival = world(Map.of(PlotFlag.PVP, true), Set.of());
        Plot peaceful = plot.withFlag(PlotFlag.PVP, false);

        assertThat(PlotFlags.valueOf(PlotFlag.PVP, Optional.of(peaceful), survival, PlotFlagsTest::nothingUnlocked))
                .isFalse();
    }

    @Test
    @DisplayName("a lock beats the plot, so a rule the whole world follows cannot be turned off")
    void alockBeatsThePlot() {
        PlotWorldSpec locked = world(Map.of(PlotFlag.PVP, false), Set.of(PlotFlag.PVP));
        Plot wantsPvp = plot.withFlag(PlotFlag.PVP, true);

        assertThat(PlotFlags.valueOf(PlotFlag.PVP, Optional.of(wantsPvp), locked, PlotFlagsTest::nothingUnlocked))
                .isFalse();
    }

    @Test
    @DisplayName("a level opens the lock for the plot that earned it, and for no other")
    void alevelOpensTheLock() {
        // Requirement fourteen and requirement seventy five meet here. SetFlag lets a plot that earned the
        // unlock write the flag and saves it; before this, the answer was the world's anyway, so the flag
        // was stored, shown as set, and did nothing at all.
        PlotWorldSpec locked = world(Map.of(PlotFlag.PVP, false), Set.of(PlotFlag.PVP));
        Plot earned = plot.withFlag(PlotFlag.PVP, true);

        assertThat(PlotFlags.valueOf(PlotFlag.PVP, Optional.of(earned), locked, (which, flag) -> true))
                .isTrue();
        assertThat(PlotFlags.valueOf(PlotFlag.PVP, Optional.of(earned), locked, PlotFlagsTest::nothingUnlocked))
                .isFalse();
    }

    @Test
    @DisplayName("changing a world default reaches every plot that never disagreed with it")
    void aworldDefaultReachesEveryQuietPlot() {
        Plot quiet = plot;
        Plot loud = plot.withFlag(PlotFlag.MOB_SPAWNING, false);
        PlotWorldSpec withMobs = world(Map.of(PlotFlag.MOB_SPAWNING, true), Set.of());

        assertThat(PlotFlags.valueOf(
                        PlotFlag.MOB_SPAWNING, Optional.of(quiet), withMobs, PlotFlagsTest::nothingUnlocked))
                .isTrue();
        assertThat(PlotFlags.valueOf(
                        PlotFlag.MOB_SPAWNING, Optional.of(loud), withMobs, PlotFlagsTest::nothingUnlocked))
                .isFalse();
    }

    @Test
    @DisplayName("an unclaimed plot follows its world")
    void anUnclaimedPlotFollowsItsWorld() {
        PlotWorldSpec survival = world(Map.of(PlotFlag.PVP, true), Set.of());

        assertThat(PlotFlags.valueOf(PlotFlag.PVP, Optional.empty(), survival, PlotFlagsTest::nothingUnlocked))
                .isTrue();
    }

    @Test
    @DisplayName("setting a flag back to nothing gives the world its say again")
    void clearingAFlagGivesTheWorldItsSay() {
        PlotWorldSpec survival = world(Map.of(PlotFlag.PVP, true), Set.of());
        Plot changed = plot.withFlag(PlotFlag.PVP, false).withFlag(PlotFlag.PVP, null);

        assertThat(changed.flag(PlotFlag.PVP)).isEmpty();
        assertThat(PlotFlags.valueOf(PlotFlag.PVP, Optional.of(changed), survival, PlotFlagsTest::nothingUnlocked))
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
        return Worlds.withFlags("creative", defaults, locked);
    }
}
