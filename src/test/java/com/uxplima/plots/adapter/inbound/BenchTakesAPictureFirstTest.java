package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlayerDirectory;
import com.uxplima.plots.adapter.outbound.contest.ContestFiles;
import com.uxplima.plots.adapter.outbound.contest.ContestSheet;
import com.uxplima.plots.adapter.outbound.snapshot.PlotSnapshots;
import com.uxplima.plots.application.AbandonPlot;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.plots.testing.Worlds;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * The staff bench photographs a plot before it takes it back from its owner.
 *
 * <p>Requirement twenty six takes a picture before any delete, and the bench's take back took none. The blocks
 * stay, but whoever claims the square next holds them at once, so the build as it was left had to be on disk
 * before the plot went. A picture that cannot be written leaves the plot where it was.
 */
final class BenchTakesAPictureFirstTest {

    private static final PlotWorldSpec SPEC = Worlds.of("creative");
    private static final PlotId PLOT = PlotId.of("creative", 0, 0);

    private final UUID ownerId = UUID.randomUUID();
    private final List<String> order = new ArrayList<>();
    private final PlotSnapshots snapshots = Mockito.mock(PlotSnapshots.class);
    private final AbandonPlot abandon = Mockito.mock(AbandonPlot.class);

    private Player staff;
    private StaffBench bench;
    private boolean pictureWritten = true;

    @BeforeEach
    void setUp() {
        World creative = MockBukkit.mock().addSimpleWorld("creative");
        staff = Mockito.mock(Player.class);
        Mockito.when(staff.getLocation()).thenReturn(new Location(creative, 10.5d, 64.0d, 10.5d));
        Mockito.when(staff.locale()).thenReturn(Locale.ENGLISH);
        Mockito.when(staff.getName()).thenReturn("staff");
        PlotRepository plots = Mockito.mock(PlotRepository.class);
        Mockito.when(plots.find(PLOT)).thenReturn(Optional.of(Plot.claimedBy(PLOT, ownerId, Instant.EPOCH)));
        Mockito.doAnswer(asked -> {
                    order.add("photographed");
                    (pictureWritten ? asked.<Runnable>getArgument(2) : asked.<Runnable>getArgument(3)).run();
                    return null;
                })
                .when(snapshots)
                .takeQuietly(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any());
        Mockito.when(abandon.run(Mockito.any(), Mockito.any())).thenAnswer(asked -> {
            order.add("taken back");
            return new AbandonPlot.Outcome.Abandoned(Plot.claimedBy(PLOT, ownerId, Instant.EPOCH));
        });
        bench = new StaffBench(
                new PlotLocations(worlds()),
                Mockito.mock(PlayerDirectory.class),
                plots,
                worlds(),
                snapshots,
                abandon,
                Mockito.mock(ClaimedWalls.class),
                Mockito.mock(ContestFreeze.class),
                Mockito.mock(ContestFiles.class),
                Mockito.mock(ContestSheet.class),
                Clock.systemUTC(),
                ZoneOffset.UTC,
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new DirectScheduler(),
                NOPLogger.NOP_LOGGER,
                (owner, plot) -> {},
                plot -> false);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the plot is photographed, then taken back from the owner the bench saw")
    void pictureFirst() {
        bench.verbs().delete(staff);

        assertThat(order).containsExactly("photographed", "taken back");
        Mockito.verify(abandon).run(ownerId, PLOT);
    }

    @Test
    @DisplayName("a picture that could not be written leaves the plot with its owner")
    void noPictureNoTakeBack() {
        pictureWritten = false;

        bench.verbs().delete(staff);

        assertThat(order).containsExactly("photographed");
        Mockito.verify(abandon, Mockito.never()).run(Mockito.any(), Mockito.any());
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
}
