package com.uxplima.plots.adapter.outbound.snapshot;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.adapter.outbound.work.PlotWorkQueue;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.plots.testing.Worlds;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * A merged build is reset whole, each square photographed before it goes.
 *
 * <p>The reset took the square underfoot: a merge of four got one generated square in the middle of the
 * build, with that square's walls standing in the roads the merge had opened. The first fix opened the roads
 * again after the squares, which wrote air over whatever was built across them, and no picture covers a road.
 */
final class PlotSnapshotsTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private final PlotId west = PlotId.of("creative", 0, 0);
    private final PlotId east = PlotId.of("creative", 1, 0);

    /** Every call the runner made on the blocks, in order. */
    private final List<String> calls = new ArrayList<>();

    private final PlotOperations operations = Mockito.mock(PlotOperations.class);

    @TempDir
    Path folder;

    private PlotSnapshots snapshots;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        Mockito.when(operations.snapshot(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any()))
                .thenAnswer(asked -> {
                    PlotId square = asked.getArgument(0);
                    calls.add("picture " + square);
                    ((Consumer<PlotWorkQueue.Outcome>) asked.getArgument(3))
                            .accept(new PlotWorkQueue.Outcome(square, 10L, 0L, true));
                    return Optional.of(1);
                });
        Mockito.when(operations.reset(Mockito.any(), Mockito.any(), Mockito.anyBoolean(), Mockito.any()))
                .thenAnswer(asked -> {
                    PlotId square = asked.getArgument(0);
                    calls.add("reset " + square);
                    ((Consumer<PlotWorkQueue.Outcome>) asked.getArgument(3))
                            .accept(new PlotWorkQueue.Outcome(square, 10L, 5L, true));
                    return Optional.of(1);
                });
        Mockito.when(operations.clear(Mockito.any(), Mockito.any(), Mockito.any()))
                .thenAnswer(asked -> {
                    PlotId square = asked.getArgument(0);
                    calls.add("clear " + square);
                    ((Consumer<PlotWorkQueue.Outcome>) asked.getArgument(2))
                            .accept(new PlotWorkQueue.Outcome(square, 10L, 5L, true));
                    return Optional.of(1);
                });
        Mockito.when(operations.openTheCrossing(Mockito.any(), Mockito.any(), Mockito.any()))
                .thenAnswer(asked -> {
                    calls.add("crossing " + asked.getArgument(0));
                    return Optional.of(1);
                });
        Mockito.when(operations.openTheSeam(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any()))
                .thenAnswer(asked -> {
                    calls.add("seam " + asked.getArgument(0) + " " + asked.getArgument(1));
                    return Optional.of(1);
                });
        Mockito.when(operations.openTheWalls(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any()))
                .thenAnswer(asked -> {
                    calls.add("walls " + asked.getArgument(0) + " " + asked.getArgument(1));
                    return Optional.of(1);
                });
        PluginSettings.SnapshotRules rules = Mockito.mock(PluginSettings.SnapshotRules.class);
        Mockito.when(rules.beforeReset()).thenReturn(true);
        snapshots = new PlotSnapshots(
                operations,
                new SnapshotFiles(folder),
                new DirectScheduler(),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                () -> rules,
                Clock.systemUTC(),
                NOPLogger.NOP_LOGGER,
                square -> square.equals(west) || square.equals(east)
                        ? Set.of(west, east)
                        : square.world().equals("square") ? four() : Set.of(square));
    }

    /** Somebody to tell, reading English. */
    private static Player owner() {
        Player owner = Mockito.mock(Player.class);
        Mockito.when(owner.locale()).thenReturn(Locale.ENGLISH);
        return owner;
    }

    @Test
    @DisplayName("every square of a merge is photographed, then reset, and the walls facing each other taken out")
    void aMergeIsResetWhole() {
        snapshots.resetKeepingAPicture(owner(), east, SPEC);

        assertThat(calls)
                .describedAs("each square's picture before its reset, both squares, and their facing walls at the end,"
                        + " the road between them left alone because no picture covers it")
                .containsExactly(
                        "picture " + west,
                        "reset " + west,
                        "picture " + east,
                        "reset " + east,
                        "walls " + west + " " + east);
    }

    @Test
    @DisplayName("a merge is cleared whole, square by square, in the same order as a reset")
    void aMergeIsClearedWhole() {
        snapshots.clearKeepingAPicture(owner(), west, SPEC);

        assertThat(calls)
                .containsExactly(
                        "picture " + west,
                        "clear " + west,
                        "picture " + east,
                        "clear " + east,
                        "walls " + west + " " + east);
    }

    @Test
    @DisplayName("a square of four takes out the walls of its four pairs and writes no road and no crossing")
    void aSquareOfFourTouchesNoRoad() {
        snapshots.resetKeepingAPicture(owner(), PlotId.of("square", 1, 1), SPEC);

        assertThat(calls).filteredOn(call -> call.startsWith("walls")).hasSize(4);
        assertThat(calls)
                .describedAs("the roads and the crossing are in no picture, and what was built on them stays")
                .noneMatch(call -> call.startsWith("seam") || call.startsWith("crossing"));
    }

    /** A merge of four in a square, in a world of its own so the other cases do not see it. */
    private static Set<PlotId> four() {
        return Set.of(
                PlotId.of("square", 0, 0),
                PlotId.of("square", 1, 0),
                PlotId.of("square", 0, 1),
                PlotId.of("square", 1, 1));
    }

    @Test
    @DisplayName("a plot on its own is photographed and reset, and no seam is touched")
    void aPlotAloneIsItself() {
        PlotId alone = PlotId.of("creative", 5, 5);

        snapshots.resetKeepingAPicture(owner(), alone, SPEC);

        assertThat(calls).containsExactly("picture " + alone, "reset " + alone);
    }
}
