package com.uxplima.plots.adapter.outbound.snapshot;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.adapter.outbound.ReadableDates;
import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.adapter.outbound.work.PlotWorkQueue;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.snapshot.SnapshotKind;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * Taking a picture of a plot, listing what has been taken, and putting one back.
 *
 * <p>It sits between the command and the two halves that do the work: the queue, which walks the blocks on
 * the regions that own them, and the files, which write and read. Neither of those should know about a
 * player and neither should the command know about a run length.
 *
 * <p>Writing the file is a disk, so it goes on the async lane. Walking the blocks is the world, so it goes
 * on the regions. This class is the only place those two are strung together, which is why the ordering is
 * only written down once.
 */
@NullMarked
public final class PlotSnapshots {

    private final PlotOperations operations;
    private final SnapshotFiles files;
    private final Scheduler scheduler;
    private final Messages messages;
    private final Supplier<PluginSettings.SnapshotRules> rules;
    private final Clock clock;
    private final Logger logger;

    /** Every square of the build a square belongs to, the square alone when it is not merged. */
    private final java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf;

    /** The root of the build a square belongs to, which a merged build's pictures are kept under. */
    private final java.util.function.UnaryOperator<PlotId> buildOf;

    public PlotSnapshots(
            PlotOperations operations,
            SnapshotFiles files,
            Scheduler scheduler,
            Messages messages,
            Supplier<PluginSettings.SnapshotRules> rules,
            Clock clock,
            Logger logger,
            java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf,
            java.util.function.UnaryOperator<PlotId> buildOf) {
        this.squaresOf = Objects.requireNonNull(squaresOf, "squaresOf");
        this.buildOf = Objects.requireNonNull(buildOf, "buildOf");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.files = Objects.requireNonNull(files, "files");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * Take one of the whole build and tell the player what it was called.
     *
     * <p>A merged build is photographed whole, its opened roads and crossings with its plots, and kept under
     * its root, so the picture is the same one whichever square it was taken from.
     */
    public void take(Player player, PlotId plot, PlotWorldSpec world) {
        PlotId root = buildOf.apply(plot);
        photograph(
                plot,
                world,
                SnapshotKind.TAKEN,
                name -> messages.send(
                        player,
                        Keys.PLOT_SNAPSHOT_TAKEN,
                        Text.placeholder("index", String.valueOf(1)),
                        Text.placeholder(
                                "count", String.valueOf(files.list(root).size()))),
                () -> messages.send(player, Keys.PLOT_SNAPSHOT_FAILED));
    }

    /**
     * Photograph every piece of the build a plot belongs to, and write them as one picture under its root.
     *
     * <p>{@code written} runs with the name once the file is on the disk and never before, which is the
     * promise every caller that writes over the build afterwards stands on. {@code failed} runs once instead
     * when any piece could not be read or the file could not be written.
     */
    private void photograph(
            PlotId plot,
            PlotWorldSpec world,
            SnapshotKind kind,
            java.util.function.Consumer<String> written,
            Runnable failed) {
        PlotId root = buildOf.apply(plot);
        List<com.uxplima.plots.domain.PlotBounds> pieces = world.grid()
                .piecesOf(squaresOf(plot).stream().map(PlotId::coordinates).toList());
        java.time.Instant at = clock.instant();
        java.util.concurrent.atomic.AtomicReferenceArray<BlockSnapshot> taken =
                new java.util.concurrent.atomic.AtomicReferenceArray<>(pieces.size());
        java.util.concurrent.atomic.AtomicInteger left = new java.util.concurrent.atomic.AtomicInteger(pieces.size());
        java.util.concurrent.atomic.AtomicBoolean broken = new java.util.concurrent.atomic.AtomicBoolean();
        Runnable once = () -> {
            if (broken.compareAndSet(false, true)) {
                failed.run();
            }
        };
        for (int index = 0; index < pieces.size(); index++) {
            int slot = index;
            boolean queued = operations
                    .snapshotOf(plot, pieces.get(index), world, snapshot -> taken.set(slot, snapshot), outcome -> {
                        if (!outcome.finished()) {
                            logger.warn("event=snapshot_unfinished plot={} kind={}", root, kind.id());
                            once.run();
                            return;
                        }
                        if (left.decrementAndGet() == 0 && !broken.get()) {
                            writeSet(root, taken, at, kind, written, once);
                        }
                    })
                    .isPresent();
            if (!queued) {
                once.run();
                return;
            }
        }
    }

    /** Write every piece as one file on the async lane, and say so only once it is on the disk. */
    private void writeSet(
            PlotId root,
            java.util.concurrent.atomic.AtomicReferenceArray<BlockSnapshot> taken,
            java.time.Instant at,
            SnapshotKind kind,
            java.util.function.Consumer<String> written,
            Runnable failed) {
        scheduler.async(() -> {
            List<BlockSnapshot> pieces = new java.util.ArrayList<>(taken.length());
            for (int index = 0; index < taken.length(); index++) {
                pieces.add(Objects.requireNonNull(taken.get(index), "a finished piece has a picture"));
            }
            try {
                String name = files.writeSet(root, pieces, at, kind, caps());
                written.accept(name);
            } catch (IOException unwritable) {
                logger.warn("event=snapshot_unwritable plot={}", root, unwritable);
                failed.run();
            }
        });
    }

    /**
     * Reset a plot, with a picture taken first when the operator asked for one.
     *
     * <p>The picture is taken before the reset rather than after, and the reset waits for it. That order is
     * the whole value of the setting: a picture taken afterwards is a picture of an empty plot.
     *
     * <p>A merged build is reset whole. Reset by the square underfoot, the rest of the build stood where it
     * was with a generated square in the middle of it and the walls of that square standing in the opened
     * roads. The whole build is photographed first, its roads and crossings with its plots, then every
     * square is reset in turn, and the roads and crossings are opened again after the last: the picture
     * holds what stood on them, so they can be put back.
     */
    public void resetKeepingAPicture(Player player, PlotId plot, PlotWorldSpec world) {
        rewriteKeepingAPicture(new Rewriting(player, plot, squaresOf(plot), world, false));
    }

    /** Every square of the build a square belongs to, in one order whichever square was asked about. */
    private List<PlotId> squaresOf(PlotId plot) {
        return squaresOf.apply(plot).stream()
                .sorted(java.util.Comparator.comparingInt(
                                (PlotId square) -> square.coordinates().x())
                        .thenComparingInt(square -> square.coordinates().z()))
                .toList();
    }

    /**
     * One reset or clear of a whole build: who asked, about which square, every square it covers, and which of
     * the two it is.
     */
    private record Rewriting(
            Player player, PlotId asked, List<PlotId> squares, PlotWorldSpec world, boolean clearing) {}

    /** Photograph the whole build, and rewrite its squares only once the picture is on the disk. */
    private void rewriteKeepingAPicture(Rewriting run) {
        if (!rules.get().beforeReset()) {
            rewrite(run, 0, 0L);
            return;
        }
        photograph(
                run.asked(),
                run.world(),
                SnapshotKind.FORCED,
                name -> rewrite(run, 0, 0L),
                () -> messages.send(run.player(), Keys.PLOT_SNAPSHOT_FAILED));
    }

    /**
     * Open the road between every two squares of the build that are next door and every crossing inside it,
     * and say it is done.
     *
     * <p>They are in the picture taken before the reset, so what stood on them can be put back.
     */
    private void openTheRoads(Rewriting run, long changed) {
        List<PlotId> squares = run.squares();
        for (int one = 0; one < squares.size(); one++) {
            for (int other = one + 1; other < squares.size(); other++) {
                if (nextDoor(squares.get(one), squares.get(other))) {
                    operations.openTheSeam(
                            run.asked(), squares.get(one), squares.get(other), squares, run.world(), done -> {});
                }
            }
        }
        for (com.uxplima.plots.domain.PlotCoordinates corner : com.uxplima.plots.domain.PlotGrid.crossingsAmong(
                squares.stream().map(PlotId::coordinates).toList())) {
            operations.openTheCrossing(
                    run.asked(), new PlotId(run.asked().world(), corner), squares, run.world(), done -> {});
        }
        messages.send(
                run.player(),
                run.clearing() ? Keys.PLOT_CLEAR_DONE : Keys.PLOT_RESET_DONE,
                Text.placeholder("plot", run.asked().toString()),
                Text.placeholder("changed", String.valueOf(changed)));
    }

    private static boolean nextDoor(PlotId one, PlotId other) {
        return Math.abs(one.coordinates().x() - other.coordinates().x())
                        + Math.abs(one.coordinates().z() - other.coordinates().z())
                == 1;
    }

    /**
     * Clear a plot, with a picture taken first when the operator asked for one.
     *
     * <p>The same order and the same switch as a reset, because it is the same risk: a clear takes down
     * everything somebody built, and a picture taken afterwards is a picture of bare ground.
     *
     * <p>A merged build is cleared whole, as it is reset whole. Cleared by the square underfoot, the rest of
     * the build stood round a bare square, and whatever was built across the opened roads stayed standing.
     */
    public void clearKeepingAPicture(Player player, PlotId plot, PlotWorldSpec world) {
        rewriteKeepingAPicture(new Rewriting(player, plot, squaresOf(plot), world, true));
    }

    /**
     * What this build has kept, newest first, for a window to lay out.
     *
     * <p>Reads the disk, so it is called from the async lane, which is where a window resolves its lists.
     */
    public List<SnapshotFiles.Stored> pictures(PlotId plot) {
        return files.list(buildOf.apply(Objects.requireNonNull(plot, "plot")));
    }

    /** How much room a picture takes, as the list and the pictures window write it. */
    public static String size(long bytes) {
        return kilobytes(bytes);
    }

    /** Read what this build has kept, newest first, from whichever of its squares somebody stands on. */
    public void list(Player player, PlotId plot) {
        scheduler.async(() -> {
            List<SnapshotFiles.Stored> held = files.list(buildOf.apply(plot));
            if (held.isEmpty()) {
                messages.send(player, Keys.PLOT_SNAPSHOT_NONE);
                return;
            }
            messages.send(player, Keys.PLOT_SNAPSHOT_HEADER);
            for (int at = 0; at < held.size(); at++) {
                SnapshotFiles.Stored one = held.get(at);
                messages.send(
                        player,
                        Keys.PLOT_SNAPSHOT_LINE,
                        Text.placeholder("index", String.valueOf(at + 1)),
                        Text.placeholder("name", one.name()),
                        Text.placeholder(
                                "when",
                                ReadableDates.moment(
                                        one.takenAt(), messages.localeOf(player), java.time.ZoneId.systemDefault())),
                        Text.placeholder("size", kilobytes(one.bytes())));
            }
        });
    }

    /**
     * Put one back over the build, every piece of it.
     *
     * <p>Refused when the build is not the shape it was when the picture was taken. A picture of four
     * plots put back after one was sold writes over somebody else's plot, and a picture of one put back over
     * four leaves three of them as they are while saying the build was restored.
     */
    public void restore(
            Player player,
            PlotId plot,
            PlotWorldSpec world,
            String written,
            Predicate<String> confirmedFor,
            String again) {
        scheduler.async(() -> {
            PlotId root = buildOf.apply(plot);
            List<SnapshotFiles.Stored> held = files.list(root);
            String name = named(held, written);
            java.util.Optional<SnapshotFiles.Stored> stored =
                    held.stream().filter(one -> one.name().equals(name)).findFirst();
            if (stored.isEmpty()) {
                messages.send(player, Keys.PLOT_SNAPSHOT_UNKNOWN, Text.placeholder("name", written));
                return;
            }
            List<BlockSnapshot> pieces;
            try {
                pieces = files.readSet(root, name).orElse(null);
            } catch (IOException unreadable) {
                logger.warn("event=snapshot_unreadable plot={} name={}", root, name, unreadable);
                messages.send(player, Keys.PLOT_SNAPSHOT_FAILED);
                return;
            }
            if (pieces == null) {
                messages.send(player, Keys.PLOT_SNAPSHOT_UNKNOWN, Text.placeholder("name", name));
                return;
            }
            List<com.uxplima.plots.domain.PlotBounds> now = world.grid()
                    .piecesOf(squaresOf(plot).stream().map(PlotId::coordinates).toList());
            if (!now.equals(pieces.stream().map(BlockSnapshot::bounds).toList())) {
                messages.send(player, Keys.PLOT_SNAPSHOT_OTHER_SHAPE, Text.placeholder("name", name));
                return;
            }
            // Asked only now, once it is known there is a picture to put back and that it fits. The answer is
            // kept against the picture and not against what was typed, so a number that has moved on to
            // another picture by the second time is asked about again rather than put back.
            if (!confirmedFor.test(name)) {
                messages.send(
                        player,
                        Keys.PLOT_SNAPSHOT_ASK,
                        Text.placeholder("name", name),
                        Text.placeholder(
                                "when",
                                ReadableDates.moment(
                                        stored.get().takenAt(),
                                        messages.localeOf(player),
                                        java.time.ZoneId.systemDefault())),
                        Text.placeholder("command", again));
                return;
            }
            messages.send(player, Keys.PLOT_SNAPSHOT_RESTORING, Text.placeholder("name", name));
            java.util.function.Consumer<PlotWorkQueue.Outcome> tally = tally(player, root, pieces.size());
            for (BlockSnapshot piece : pieces) {
                operations.restore(plot, world, piece, tally);
            }
        });
    }

    /**
     * The picture somebody meant: its number in the list, newest first, or its name.
     *
     * <p>A name is the time in milliseconds and a kind, {@code 1790149277294-taken}, which nobody types from a
     * chat line. The number is what the list shows first, so {@code restore 1} puts back the newest. A name
     * always carries its kind after a dash, so a bare number is never one, and a number past the end is
     * handed on as written to be refused as unknown.
     */
    static String named(List<SnapshotFiles.Stored> held, String written) {
        if (!written.isEmpty() && written.chars().allMatch(Character::isDigit) && written.length() < 6) {
            int number = Integer.parseInt(written);
            if (number >= 1 && number <= held.size()) {
                return held.get(number - 1).name();
            }
        }
        return written;
    }

    /** One line once the last piece is down, or one when the first of them stops. */
    private java.util.function.Consumer<PlotWorkQueue.Outcome> tally(Player player, PlotId root, int pieces) {
        java.util.concurrent.atomic.AtomicInteger left = new java.util.concurrent.atomic.AtomicInteger(pieces);
        java.util.concurrent.atomic.AtomicLong changed = new java.util.concurrent.atomic.AtomicLong();
        java.util.concurrent.atomic.AtomicBoolean broken = new java.util.concurrent.atomic.AtomicBoolean();
        return outcome -> {
            if (!outcome.finished()) {
                if (broken.compareAndSet(false, true)) {
                    messages.send(player, Keys.PLOT_RESET_FAILED);
                }
                return;
            }
            changed.addAndGet(outcome.blocksChanged());
            if (left.decrementAndGet() == 0 && !broken.get()) {
                messages.send(
                        player,
                        Keys.PLOT_RESET_DONE,
                        Text.placeholder("plot", root.toString()),
                        Text.placeholder("changed", String.valueOf(changed.get())));
            }
        };
    }

    /** Reset or clear one square, and go on to the next once it is done. */
    private void rewrite(Rewriting run, int index, long changed) {
        java.util.function.Consumer<PlotWorkQueue.Outcome> next = outcome -> {
            if (!outcome.finished()) {
                messages.send(run.player(), run.clearing() ? Keys.PLOT_CLEAR_FAILED : Keys.PLOT_RESET_FAILED);
                return;
            }
            if (index + 1 == run.squares().size()) {
                openTheRoads(run, changed + outcome.blocksChanged());
                return;
            }
            rewrite(run, index + 1, changed + outcome.blocksChanged());
        };
        PlotId square = run.squares().get(index);
        if (run.clearing()) {
            operations.clear(square, run.world(), next);
        } else {
            operations.reset(square, run.world(), true, next);
        }
    }

    /**
     * Take a picture of a plot with nobody watching, and say when it is safely written.
     *
     * <p>Every other way in here belongs to a player who pressed something and is told what happened.
     * This one is for the plugin taking a plot back from somebody who has not logged in for three months,
     * where there is nobody to tell and where the picture has to be on disk before the blocks go.
     *
     * <p>{@code then} runs only when the picture was taken and written. A caller that carried on regardless
     * would be a caller that deletes a build it failed to photograph. {@code failed} runs instead when it
     * was not, so a caller with somebody waiting can tell them: a member of staff who pressed release, or an
     * owner told a template is on its way, used to hear nothing at all when the picture failed.
     */
    public void takeQuietly(PlotId plot, PlotWorldSpec world, Runnable then, Runnable failed) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(then, "then");
        Objects.requireNonNull(failed, "failed");
        // The whole build. A merged plot taken back from an owner three months gone goes whole, and a picture
        // of its root alone was all they could ever have been given back.
        photograph(plot, world, SnapshotKind.FORCED, name -> then.run(), failed);
    }

    /**
     * Take a picture because a timer asked, with nobody to tell.
     *
     * <p>Marked as the timer's rather than as a forced one, because it is not one: forced means the plugin
     * was about to write over the plot. They share their room on the disk, which is a different question
     * and one the cap answers.
     */
    public void takeOnTheTimer(PlotId plot, PlotWorldSpec world) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(world, "world");
        // The whole build, as a picture taken by hand is: a timer that photographed the root alone kept nothing
        // of the rest of a merge.
        photograph(
                plot,
                world,
                SnapshotKind.SCHEDULED,
                name -> {},
                () -> logger.warn("event=snapshot_unfinished plot={} reason=scheduled", plot));
    }

    /** How many of each kind this plot keeps, read fresh so a reload takes effect on the next picture. */
    private SnapshotFiles.Caps caps() {
        return new SnapshotFiles.Caps(rules.get().keep(), rules.get().keepAutomatic());
    }

    /** A file size a player can read, which is kilobytes and never bytes. */
    private static String kilobytes(long bytes) {
        return Math.max(1L, bytes / 1024L) + " kB";
    }
}
