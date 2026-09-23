package com.uxplima.plots.adapter.inbound;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.adapter.outbound.snapshot.PlotSnapshots;
import com.uxplima.plots.application.AbandonPlot;
import com.uxplima.plots.application.InactivePlots;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.expiry.Dormancy;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * Taking a plot back from an owner who stopped coming, and what stops it.
 *
 * <p>Requirement seventy eight. The plot is photographed first and taken only once the picture is on the
 * disk; an owner who came back while it was taken keeps it; a picture that failed takes nothing; and a server
 * that has not switched the automatic release on releases nothing by itself.
 */
final class PlotReleaseTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private final UUID owner = UUID.randomUUID();
    private final Plot plot = Plot.claimedBy(PlotId.of("creative", 0, 0), owner, Instant.EPOCH);
    private final InactivePlots.Dormant dormant =
            new InactivePlots.Dormant(plot, Dormancy.State.EXPIRED, Instant.EPOCH);

    private final InactivePlots inactive = Mockito.mock(InactivePlots.class);
    private final AbandonPlot abandon = Mockito.mock(AbandonPlot.class);
    private final PlotSnapshots snapshots = Mockito.mock(PlotSnapshots.class);
    private final ClaimedWalls walls = Mockito.mock(ClaimedWalls.class);

    private boolean automatic = true;

    /** Whether the picture reaches the disk, which a test sets. */
    private boolean pictureWritten = true;

    @BeforeEach
    void setUp() {
        Mockito.when(inactive.expired()).thenReturn(List.of(dormant));
        Mockito.when(inactive.stillExpired(plot.id())).thenReturn(Optional.of(dormant));
        Mockito.when(abandon.run(owner, plot.id())).thenReturn(new AbandonPlot.Outcome.Abandoned(plot));
        Mockito.doAnswer(asked -> {
                    ((Runnable) asked.getArgument(pictureWritten ? 2 : 3)).run();
                    return null;
                })
                .when(snapshots)
                .takeQuietly(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any());
    }

    private PlotRelease release() {
        return new PlotRelease(
                inactive,
                abandon,
                snapshots,
                worlds(),
                walls,
                () -> new Dormancy(Duration.ofDays(30), Duration.ofDays(90), Duration.ofDays(1), automatic),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                NOPLogger.NOP_LOGGER);
    }

    @Test
    @DisplayName("an expired plot is photographed, then taken back and its wall repainted")
    void anExpiredPlotIsTaken() {
        release().sweep();

        Mockito.verify(abandon).run(owner, plot.id());
        Mockito.verify(walls).released(plot.id());
    }

    @Test
    @DisplayName("an owner who came back while the picture was taken keeps the plot")
    void aReturningOwnerKeepsIt() {
        Mockito.when(inactive.stillExpired(plot.id())).thenReturn(Optional.empty());

        release().sweep();

        Mockito.verify(abandon, Mockito.never()).run(Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("a picture that did not reach the disk takes nothing")
    void noPictureTakesNothing() {
        pictureWritten = false;

        release().sweep();

        Mockito.verify(abandon, Mockito.never()).run(Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("a server that has not switched the release on releases nothing by itself")
    void offReleasesNothing() {
        automatic = false;

        release().sweep();

        Mockito.verifyNoInteractions(snapshots);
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
