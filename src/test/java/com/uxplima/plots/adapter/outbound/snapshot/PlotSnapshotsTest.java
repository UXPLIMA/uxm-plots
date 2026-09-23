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
import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.snapshot.SnapshotBuilder;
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
 * A merged build is photographed, reset and put back whole, its opened roads with its plots.
 *
 * <p>The reset took the square underfoot, and a picture held one square: what was built across the roads a
 * merge opened was in no picture. The first whole-build reset then opened the roads again and wrote air over
 * them with nothing to put it back from. A picture of a build is every piece of it now, kept under its root,
 * and the roads are opened only once that picture is on the disk.
 */
final class PlotSnapshotsTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private final PlotId west = PlotId.of("creative", 0, 0);
    private final PlotId east = PlotId.of("creative", 1, 0);

    /** Every call the runner made on the blocks, in order. */
    private final List<String> calls = new ArrayList<>();

    /** Which squares the merge holds right now, which a test changes to reshape it. */
    private Set<PlotId> merged = Set.of(west, east);

    private final PlotOperations operations = Mockito.mock(PlotOperations.class);

    @TempDir
    Path folder;

    private PlotSnapshots snapshots;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        Mockito.when(operations.snapshotOf(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any()))
                .thenAnswer(asked -> {
                    PlotBounds bounds = asked.getArgument(1);
                    calls.add("picture " + bounds);
                    ((Consumer<BlockSnapshot>) asked.getArgument(3)).accept(air(bounds));
                    ((Consumer<PlotWorkQueue.Outcome>) asked.getArgument(4))
                            .accept(new PlotWorkQueue.Outcome(asked.getArgument(0), 1L, 0L, true));
                    return Optional.of(1);
                });
        Mockito.when(operations.reset(Mockito.any(), Mockito.any(), Mockito.anyBoolean(), Mockito.any()))
                .thenAnswer(asked -> rewrote("reset", asked.getArgument(0), asked.getArgument(3)));
        Mockito.when(operations.clear(Mockito.any(), Mockito.any(), Mockito.any()))
                .thenAnswer(asked -> rewrote("clear", asked.getArgument(0), asked.getArgument(2)));
        Mockito.when(operations.restore(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any()))
                .thenAnswer(asked -> {
                    BlockSnapshot piece = asked.getArgument(2);
                    return rewrote("restore", piece.bounds(), asked.getArgument(3));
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
        PluginSettings.SnapshotRules rules = Mockito.mock(PluginSettings.SnapshotRules.class);
        Mockito.when(rules.beforeReset()).thenReturn(true);
        Mockito.when(rules.keep()).thenReturn(5);
        Mockito.when(rules.keepAutomatic()).thenReturn(5);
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
                square -> merged.contains(square) ? merged : square.world().equals("square") ? four() : Set.of(square),
                square -> merged.contains(square) ? west : square);
    }

    @SuppressWarnings("unchecked")
    private Optional<Integer> rewrote(String verb, Object what, Object whenDone) {
        calls.add(verb + " " + what);
        ((Consumer<PlotWorkQueue.Outcome>) whenDone).accept(new PlotWorkQueue.Outcome(west, 1L, 5L, true));
        return Optional.of(1);
    }

    /** A picture of nothing but air over a rectangle, one block high, which is all these cases need. */
    private static BlockSnapshot air(PlotBounds bounds) {
        SnapshotBuilder builder = new SnapshotBuilder(bounds, 0, 0);
        for (long block = 0; block < builder.expected(); block++) {
            builder.accept("AIR");
        }
        return builder.build();
    }

    /** Somebody to tell, reading English. */
    private static Player owner() {
        Player owner = Mockito.mock(Player.class);
        Mockito.when(owner.locale()).thenReturn(Locale.ENGLISH);
        return owner;
    }

    @Test
    @DisplayName("the whole merge is photographed, road and all, then each square reset, then the road opened")
    void aMergeIsResetWhole() {
        snapshots.resetKeepingAPicture(owner(), east, SPEC);

        assertThat(calls)
                .describedAs("the road is in the picture before anything is written, and opened only after")
                .containsExactly(
                        "picture " + SPEC.grid().bounds(west.coordinates()),
                        "picture " + SPEC.grid().bounds(east.coordinates()),
                        "picture " + new PlotBounds(8, 0, 9, 7),
                        "reset " + west,
                        "reset " + east,
                        "seam " + west + " " + east);
    }

    @Test
    @DisplayName("a merge is cleared whole, in the same order as a reset")
    void aMergeIsClearedWhole() {
        snapshots.clearKeepingAPicture(owner(), west, SPEC);

        assertThat(calls)
                .filteredOn(call -> !call.startsWith("picture"))
                .containsExactly("clear " + west, "clear " + east, "seam " + west + " " + east);
    }

    @Test
    @DisplayName("a square of four is nine pieces in its picture, and has its roads and crossing opened after")
    void aSquareOfFour() {
        snapshots.resetKeepingAPicture(owner(), PlotId.of("square", 1, 1), SPEC);

        assertThat(calls).filteredOn(call -> call.startsWith("picture")).hasSize(9);
        assertThat(calls).filteredOn(call -> call.startsWith("seam")).hasSize(4);
        assertThat(calls).contains("crossing " + PlotId.of("square", 0, 0));
    }

    @Test
    @DisplayName("a plot on its own is one picture and one reset, and no road is touched")
    void aPlotAloneIsItself() {
        PlotId alone = PlotId.of("creative", 5, 5);

        snapshots.resetKeepingAPicture(owner(), alone, SPEC);

        assertThat(calls).containsExactly("picture " + SPEC.grid().bounds(alone.coordinates()), "reset " + alone);
    }

    @Test
    @DisplayName("a picture taken from one square is put back whole from the other, road included")
    void aPictureIsPutBackWhole() {
        snapshots.take(owner(), east, SPEC);
        String name = new SnapshotFiles(folder).list(west).get(0).name();
        calls.clear();

        snapshots.restore(owner(), west, SPEC, name, picture -> true, "");

        assertThat(calls)
                .containsExactlyInAnyOrder(
                        "restore " + SPEC.grid().bounds(west.coordinates()),
                        "restore " + SPEC.grid().bounds(east.coordinates()),
                        "restore " + new PlotBounds(8, 0, 9, 7));
    }

    @Test
    @DisplayName("a picture is put back by its number in the list, newest first, as well as by its name")
    void aPictureIsPutBackByItsNumber() {
        snapshots.take(owner(), west, SPEC);
        List<SnapshotFiles.Stored> held = new SnapshotFiles(folder).list(west);
        calls.clear();

        snapshots.restore(owner(), west, SPEC, "1", picture -> true, "");

        assertThat(calls).isNotEmpty().allMatch(call -> call.startsWith("restore "));
        assertThat(PlotSnapshots.named(held, "1")).isEqualTo(held.get(0).name());
        assertThat(PlotSnapshots.named(held, "2"))
                .describedAs("a number past the end is handed on as written, to be refused as unknown")
                .isEqualTo("2");
        assertThat(PlotSnapshots.named(held, held.get(0).name()))
                .isEqualTo(held.get(0).name());
    }

    @Test
    @DisplayName("a picture that is not there is refused before anybody is asked to confirm it")
    void anUnknownPictureIsNotAskedAbout() {
        snapshots.take(owner(), west, SPEC);
        List<String> asked = new ArrayList<>();
        calls.clear();

        snapshots.restore(owner(), west, SPEC, "9", picture -> asked.add(picture), "");
        snapshots.restore(owner(), west, SPEC, "1790149277294-taken", picture -> asked.add(picture), "");

        assertThat(asked)
                .describedAs("a question about a picture that does not exist, in a reset's words, asked the"
                        + " owner to confirm taking everything down for nothing")
                .isEmpty();
        assertThat(calls).isEmpty();
    }

    @Test
    @DisplayName("the first time is a question about the picture it resolved to, and nothing is put back")
    void theFirstTimeIsAQuestion() {
        snapshots.take(owner(), west, SPEC);
        String newest = new SnapshotFiles(folder).list(west).get(0).name();
        List<String> asked = new ArrayList<>();
        calls.clear();

        snapshots.restore(
                owner(),
                west,
                SPEC,
                "1",
                picture -> {
                    asked.add(picture);
                    return false;
                },
                "");

        assertThat(asked)
                .describedAs("kept against the picture and not the number, so a number that moves on is asked"
                        + " about again")
                .containsExactly(newest);
        assertThat(calls).isEmpty();
    }

    @Test
    @DisplayName("a picture of a merge is refused once the build has another shape")
    void anotherShapeIsRefused() {
        snapshots.take(owner(), east, SPEC);
        String name = new SnapshotFiles(folder).list(west).get(0).name();
        calls.clear();
        merged = Set.of(west, PlotId.of("creative", 0, 1));

        snapshots.restore(owner(), west, SPEC, name, picture -> true, "");

        assertThat(calls)
                .describedAs("put back, it would write over the square east of it, which the build no longer holds")
                .isEmpty();
    }

    @Test
    @DisplayName("a quiet take before a release is of the whole merge, and what follows waits for it")
    void aQuietTakeIsWhole() {
        List<String> ran = new ArrayList<>();

        snapshots.takeQuietly(
                east,
                SPEC,
                () -> ran.add("then " + new SnapshotFiles(folder).list(west).size()),
                () -> {
                    ran.add("failed");
                });

        assertThat(calls).filteredOn(call -> call.startsWith("picture")).hasSize(3);
        assertThat(ran)
                .describedAs("run once, and only when the picture of the whole build is already on the disk")
                .containsExactly("then 1");
    }

    @Test
    @DisplayName("a quiet take that could not read a piece says so once and runs nothing")
    @SuppressWarnings("unchecked")
    void aQuietTakeThatFailsRunsNothing() {
        Mockito.doAnswer(asked -> {
                    ((Consumer<PlotWorkQueue.Outcome>) asked.getArgument(4))
                            .accept(new PlotWorkQueue.Outcome(asked.getArgument(0), 1L, 0L, false));
                    return Optional.of(1);
                })
                .when(operations)
                .snapshotOf(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any());
        List<String> ran = new ArrayList<>();

        snapshots.takeQuietly(east, SPEC, () -> ran.add("then"), () -> ran.add("failed"));

        assertThat(ran)
                .describedAs("a build it failed to photograph is a build that is not taken back")
                .containsExactly("failed");
    }

    /** A merge of four in a square, in a world of its own so the other cases do not see it. */
    private static Set<PlotId> four() {
        return Set.of(
                PlotId.of("square", 0, 0),
                PlotId.of("square", 1, 0),
                PlotId.of("square", 0, 1),
                PlotId.of("square", 1, 1));
    }
}
