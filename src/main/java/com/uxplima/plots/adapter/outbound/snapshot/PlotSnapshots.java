package com.uxplima.plots.adapter.outbound.snapshot;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.PluginSettings;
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

    public PlotSnapshots(
            PlotOperations operations,
            SnapshotFiles files,
            Scheduler scheduler,
            Messages messages,
            Supplier<PluginSettings.SnapshotRules> rules,
            Clock clock,
            Logger logger,
            java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf) {
        this.squaresOf = Objects.requireNonNull(squaresOf, "squaresOf");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.files = Objects.requireNonNull(files, "files");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Take one and tell the player what it was called. */
    public void take(Player player, PlotId plot, PlotWorldSpec world) {
        operations.snapshot(plot, world, snapshot -> writeAndTell(player, plot, snapshot), outcome -> {
            if (!outcome.finished()) {
                messages.send(player, Keys.PLOT_SNAPSHOT_FAILED);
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
     * roads. Every square is photographed and reset in turn, and the walls the resets painted back where the
     * squares face each other are taken out once the last one is done. The roads between the squares and
     * the crossing are left as they are: no picture covers them, and writing over them would take down
     * whatever was built across them with nothing to put it back from.
     */
    public void resetKeepingAPicture(Player player, PlotId plot, PlotWorldSpec world) {
        eachSquareKeepingAPicture(new Rewriting(player, plot, squaresOf(plot), world, false), 0, 0L);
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

    /** Photograph and rewrite one square, then go on to the next, and open the seams after the last. */
    private void eachSquareKeepingAPicture(Rewriting run, int index, long changed) {
        if (index == run.squares().size()) {
            takeOutTheFacingWalls(run, changed);
            return;
        }
        PlotId square = run.squares().get(index);
        if (!rules.get().beforeReset()) {
            rewrite(run, index, changed);
            return;
        }
        operations.snapshot(square, run.world(), snapshot -> write(square, snapshot), outcome -> {
            if (!outcome.finished()) {
                messages.send(run.player(), Keys.PLOT_SNAPSHOT_FAILED);
                return;
            }
            rewrite(run, index, changed);
        });
    }

    /**
     * Take out the walls every two squares of the build that are next door face each other with, and say it
     * is done.
     *
     * <p>Only those two lines are written, inside squares that were photographed first. The road between them
     * and any crossing are in no picture and are left alone.
     */
    private void takeOutTheFacingWalls(Rewriting run, long changed) {
        List<PlotId> squares = run.squares();
        for (int one = 0; one < squares.size(); one++) {
            for (int other = one + 1; other < squares.size(); other++) {
                if (nextDoor(squares.get(one), squares.get(other))) {
                    operations.openTheWalls(squares.get(one), squares.get(other), run.world(), done -> {});
                }
            }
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
        eachSquareKeepingAPicture(new Rewriting(player, plot, squaresOf(plot), world, true), 0, 0L);
    }

    /** Read what this plot has kept, newest first. */
    public void list(Player player, PlotId plot) {
        scheduler.async(() -> {
            List<SnapshotFiles.Stored> held = files.list(plot);
            if (held.isEmpty()) {
                messages.send(player, Keys.PLOT_SNAPSHOT_NONE);
                return;
            }
            messages.send(player, Keys.PLOT_SNAPSHOT_HEADER);
            for (SnapshotFiles.Stored one : held) {
                messages.send(
                        player,
                        Keys.PLOT_SNAPSHOT_LINE,
                        Text.placeholder("name", one.name()),
                        Text.placeholder("when", one.takenAt().toString()),
                        Text.placeholder("size", kilobytes(one.bytes())));
            }
        });
    }

    /** Put one back over the plot. */
    public void restore(Player player, PlotId plot, PlotWorldSpec world, String name) {
        scheduler.async(() -> {
            BlockSnapshot snapshot;
            try {
                snapshot = files.read(plot, name).orElse(null);
            } catch (IOException unreadable) {
                logger.warn("event=snapshot_unreadable plot={} name={}", plot, name, unreadable);
                messages.send(player, Keys.PLOT_SNAPSHOT_FAILED);
                return;
            }
            if (snapshot == null) {
                messages.send(player, Keys.PLOT_SNAPSHOT_UNKNOWN, Text.placeholder("name", name));
                return;
            }
            messages.send(player, Keys.PLOT_SNAPSHOT_RESTORING, Text.placeholder("name", name));
            operations.restore(plot, world, snapshot, outcome -> tellHowItWent(player, outcome));
        });
    }

    /** Reset or clear one square, and go on to the next once it is done. */
    private void rewrite(Rewriting run, int index, long changed) {
        java.util.function.Consumer<PlotWorkQueue.Outcome> next = outcome -> {
            if (!outcome.finished()) {
                messages.send(run.player(), run.clearing() ? Keys.PLOT_CLEAR_FAILED : Keys.PLOT_RESET_FAILED);
                return;
            }
            eachSquareKeepingAPicture(run, index + 1, changed + outcome.blocksChanged());
        };
        PlotId square = run.squares().get(index);
        if (run.clearing()) {
            operations.clear(square, run.world(), next);
        } else {
            operations.reset(square, run.world(), true, next);
        }
    }

    private void tellHowItWent(Player player, PlotWorkQueue.Outcome outcome) {
        if (!outcome.finished()) {
            messages.send(player, Keys.PLOT_RESET_FAILED);
            return;
        }
        messages.send(
                player,
                Keys.PLOT_RESET_DONE,
                Text.placeholder("plot", outcome.plot().toString()),
                Text.placeholder("changed", String.valueOf(outcome.blocksChanged())));
    }

    private void writeAndTell(Player player, PlotId plot, BlockSnapshot snapshot) {
        scheduler.async(() -> {
            try {
                String name = files.write(plot, snapshot, clock.instant(), SnapshotKind.TAKEN, caps());
                messages.send(
                        player,
                        Keys.PLOT_SNAPSHOT_TAKEN,
                        Text.placeholder("name", name),
                        Text.placeholder(
                                "count", String.valueOf(files.list(plot).size())));
            } catch (IOException unwritable) {
                logger.warn("event=snapshot_unwritable plot={}", plot, unwritable);
                messages.send(player, Keys.PLOT_SNAPSHOT_FAILED);
            }
        });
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
        operations.snapshot(plot, world, snapshot -> writeThen(plot, snapshot, then, failed), outcome -> {
            if (!outcome.finished()) {
                logger.warn("event=snapshot_unfinished plot={} reason=quiet_take", plot);
                failed.run();
            }
        });
    }

    /** The same write, with something to run once the file is on the disk. */
    private void writeThen(PlotId plot, BlockSnapshot snapshot, Runnable then, Runnable failed) {
        scheduler.async(() -> {
            try {
                files.write(plot, snapshot, clock.instant(), SnapshotKind.FORCED, caps());
                then.run();
            } catch (IOException unwritable) {
                // Nothing runs. A build that could not be photographed is a build that is not taken back.
                logger.warn("event=snapshot_unwritable plot={}", plot, unwritable);
                failed.run();
            }
        });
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
        operations.snapshot(plot, world, snapshot -> writeQuietly(plot, snapshot, SnapshotKind.SCHEDULED), outcome -> {
            if (!outcome.finished()) {
                logger.warn("event=snapshot_unfinished plot={} reason=scheduled", plot);
            }
        });
    }

    /** How many of each kind this plot keeps, read fresh so a reload takes effect on the next picture. */
    private SnapshotFiles.Caps caps() {
        return new SnapshotFiles.Caps(rules.get().keep(), rules.get().keepAutomatic());
    }

    /** The same write with nobody to tell, which the automatic one before a reset uses. */
    private void write(PlotId plot, BlockSnapshot snapshot) {
        writeQuietly(plot, snapshot, SnapshotKind.FORCED);
    }

    /** The write with nobody to tell, which the two the plugin takes on its own share. */
    private void writeQuietly(PlotId plot, BlockSnapshot snapshot, SnapshotKind kind) {
        scheduler.async(() -> {
            try {
                files.write(plot, snapshot, clock.instant(), kind, caps());
            } catch (IOException unwritable) {
                logger.warn("event=snapshot_unwritable plot={}", plot, unwritable);
            }
        });
    }

    /** A file size a player can read, which is kilobytes and never bytes. */
    private static String kilobytes(long bytes) {
        return Math.max(1L, bytes / 1024L) + " kB";
    }
}
