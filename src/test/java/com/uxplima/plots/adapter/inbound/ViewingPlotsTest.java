package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.adapter.outbound.snapshot.ArchiveFiles;
import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.adapter.outbound.work.PlotWorkQueue;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.snapshot.SnapshotBuilder;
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
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * A merged winner is shown by the square it was entered from, and the viewer is told it is a part.
 *
 * <p>A winner is kept whole, which for a merge is more ground than one viewing plot holds. Shown as its first
 * piece it would have been whichever rectangle sorted first, a road as likely as the build.
 */
final class ViewingPlotsTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private final PlotId entered = PlotId.of("creative", 1, 0);
    private final PlotId viewingPlot = PlotId.of("creative", 9, 9);

    @TempDir
    Path folder;

    private final PlotOperations operations = Mockito.mock(PlotOperations.class);
    private final List<BlockSnapshot> shown = new ArrayList<>();

    private PlayerMock viewer;
    private ArchiveFiles files;
    private ViewingPlots viewing;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        viewer = MockBukkit.mock().addPlayer();
        files = new ArchiveFiles(folder);
        Mockito.when(operations.reset(Mockito.any(), Mockito.any(), Mockito.anyBoolean(), Mockito.any()))
                .thenAnswer(asked -> {
                    ((Consumer<PlotWorkQueue.Outcome>) asked.getArgument(3))
                            .accept(new PlotWorkQueue.Outcome(viewingPlot, 1, 1, true));
                    return Optional.of(1);
                });
        Mockito.when(operations.show(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any()))
                .thenAnswer(asked -> {
                    shown.add(asked.getArgument(2));
                    return Optional.of(1);
                });
        viewing = new ViewingPlots(
                files,
                operations,
                nobodyOwnsAnything(),
                worlds(),
                Mockito.mock(PlotTravel.class),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new DirectScheduler(),
                () -> new PluginSettings.Viewing(List.of(viewingPlot), Duration.ofMinutes(5)),
                Clock.fixed(Instant.parse("2026-10-07T06:00:00Z"), ZoneOffset.UTC),
                NOPLogger.NOP_LOGGER,
                plot -> false);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a merged winner shows the square it was entered from, and says it is a part")
    void aMergedWinnerShowsItsEnteredSquare() throws java.io.IOException {
        PlotBounds west = SPEC.grid().bounds(PlotId.of("creative", 0, 0).coordinates());
        PlotBounds east = SPEC.grid().bounds(entered.coordinates());
        String name =
                files.keepSet(entered, List.of(air(west), air(east), air(new PlotBounds(8, 0, 9, 7))), Instant.EPOCH);

        viewing.show(viewer, build(name));

        assertThat(shown)
                .singleElement()
                .satisfies(piece -> assertThat(piece.bounds()).isEqualTo(east));
        assertThat(said()).anyMatch(line -> line.contains("more than one plot"));
    }

    @Test
    @DisplayName("a winner of one plot is shown as it was, with nothing said about parts")
    void aSinglePlotIsShownWhole() throws java.io.IOException {
        PlotBounds square = SPEC.grid().bounds(entered.coordinates());
        String name = files.keep(entered, air(square), Instant.EPOCH);

        viewing.show(viewer, build(name));

        assertThat(shown)
                .singleElement()
                .satisfies(piece -> assertThat(piece.bounds()).isEqualTo(square));
        assertThat(said()).noneMatch(line -> line.contains("more than one plot"));
    }

    private ArchivedBuild build(String file) {
        return new ArchivedBuild(
                "build-off", "The Build Off", 1, entered, Set.of(UUID.randomUUID()), null, 4.5d, Instant.EPOCH, file);
    }

    private List<String> said() {
        List<String> lines = new ArrayList<>();
        for (String line = viewer.nextMessage(); line != null; line = viewer.nextMessage()) {
            lines.add(line);
        }
        return lines;
    }

    private static BlockSnapshot air(PlotBounds bounds) {
        SnapshotBuilder builder = new SnapshotBuilder(bounds, 0, 0);
        for (long block = 0; block < builder.expected(); block++) {
            builder.accept("AIR");
        }
        return builder.build();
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

    private static PlotRepository nobodyOwnsAnything() {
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
