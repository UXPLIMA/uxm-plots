package com.uxplima.plots.adapter.inbound.listener;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;

import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.inbound.RedstoneLimiter;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * A piston machine is counted with the plot's redstone and switched off with it.
 *
 * <p>Requirement nineteen pauses the plot whose redstone runs away. It counted current changing on a wire and
 * nothing else, and the classic lag machine is a piston clock or a flying machine, which moves blocks far more
 * often than it changes current: the plot running one was never counted and never paused.
 */
final class PistonLimitTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private World creative;
    private WorldFlagListener listener;

    @BeforeEach
    void setUp() {
        creative = MockBukkit.mock().addSimpleWorld("creative");
        PlotLocations where = new PlotLocations(worlds());
        RedstoneLimiter limiter = new RedstoneLimiter(
                () -> new PluginSettings.Redstone(true, 3, Duration.ofSeconds(30L), List.of()),
                NOPLogger.NOP_LOGGER,
                Clock.fixed(Instant.parse("2026-09-23T12:00:00Z"), ZoneOffset.UTC));
        listener = new WorldFlagListener(new PlotFlagLookup(where, plots(), (plot, flag) -> false), where, limiter);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a piston that moves more often than the plot is allowed is stopped, out and back")
    void aPistonClockIsPaused() {
        Block piston = creative.getBlockAt(3, 64, 3);

        List<Boolean> stopped = new java.util.ArrayList<>();
        for (int moved = 0; moved < 4; moved++) {
            BlockPistonExtendEvent out = Mockito.mock(BlockPistonExtendEvent.class);
            Mockito.when(out.getBlock()).thenReturn(piston);
            listener.onPistonOut(out);
            stopped.add(Mockito.mockingDetails(out).getInvocations().stream()
                    .anyMatch(call -> call.getMethod().getName().equals("setCancelled")));
        }
        BlockPistonRetractEvent back = Mockito.mock(BlockPistonRetractEvent.class);
        Mockito.when(back.getBlock()).thenReturn(piston);
        listener.onPistonIn(back);

        assertThat(stopped)
                .describedAs("three moves a second are allowed, and the fourth switches the plot off")
                .containsExactly(false, false, false, true);
        Mockito.verify(back).setCancelled(true);
    }

    private static PlotWorlds worlds() {
        return new PlotWorlds() {
            @Override
            public Optional<PlotWorldSpec> find(String world) {
                return SPEC.world().equals(world) ? Optional.of(SPEC) : Optional.empty();
            }

            @Override
            public List<PlotWorldSpec> all() {
                return List.of(SPEC);
            }
        };
    }

    private static PlotRepository plots() {
        return new PlotRepository() {
            @Override
            public Optional<Plot> find(PlotId id) {
                return Optional.empty();
            }

            @Override
            public List<Plot> named(String name) {
                return List.of();
            }

            @Override
            public List<Plot> all() {
                return List.of();
            }

            @Override
            public List<Plot> ownedBy(UUID ownerId) {
                return List.of();
            }

            @Override
            public int countIn(UUID ownerId, String world) {
                return 0;
            }

            @Override
            public int countEverywhere(UUID ownerId) {
                return 0;
            }

            @Override
            public void save(Plot plot) {}

            @Override
            public void delete(PlotId id) {}
        };
    }
}
