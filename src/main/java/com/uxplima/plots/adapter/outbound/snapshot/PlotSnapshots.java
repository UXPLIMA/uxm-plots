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

    public PlotSnapshots(
            PlotOperations operations,
            SnapshotFiles files,
            Scheduler scheduler,
            Messages messages,
            Supplier<PluginSettings.SnapshotRules> rules,
            Clock clock,
            Logger logger) {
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
     */
    public void resetKeepingAPicture(Player player, PlotId plot, PlotWorldSpec world) {
        if (!rules.get().beforeReset()) {
            reset(player, plot, world);
            return;
        }
        operations.snapshot(plot, world, snapshot -> write(plot, snapshot), outcome -> {
            if (!outcome.finished()) {
                messages.send(player, Keys.PLOT_SNAPSHOT_FAILED);
                return;
            }
            reset(player, plot, world);
        });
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

    private void reset(Player player, PlotId plot, PlotWorldSpec world) {
        operations.reset(plot, world, true, outcome -> tellHowItWent(player, outcome));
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
                String name =
                        files.write(plot, snapshot, clock.instant(), rules.get().keep());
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

    /** The same write with nobody to tell, which the automatic one before a reset uses. */
    private void write(PlotId plot, BlockSnapshot snapshot) {
        scheduler.async(() -> {
            try {
                files.write(plot, snapshot, clock.instant(), rules.get().keep());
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
