package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlayerDirectory;
import com.uxplima.plots.adapter.outbound.snapshot.PlotSnapshots;
import com.uxplima.plots.application.AbandonPlot;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * What a member of staff may do to any plot, whoever owns it.
 *
 * <p>Requirement eighty one, which is a list of five things over a plot and one over a contest. Every one
 * of them already existed as something an owner may do to their own; what was missing is the person who
 * may do it to somebody else's, which on a server of any size is the whole job.
 *
 * <p><b>Every one of them is written in the log with who did it.</b> These are the verbs that take a build
 * down, hand a plot to somebody else and let go of a contest lock. A server where any of that happens with
 * nobody's name against it is a server where it happens, and an owner asking what became of their plot
 * deserves an answer that exists.
 *
 * <p>A picture is taken before the one that writes blocks, by the same path an owner's own reset takes, so
 * the rule that protects a build does not depend on who asked.
 *
 * <p><b>Where they are standing is read first and everything else after.</b> A player's location belongs to
 * the region that owns them and the plot store is a database, so the two cannot be read on one thread: the
 * verb arrives on the region, takes the coordinate, and hands the rest to the async lane.
 *
 * <p>Nothing here checks a permission. The command layer does that, once, in an annotation somebody can
 * read beside the verb.
 */
@NullMarked
public final class StaffBench {

    /**
     * The bench, as the command layer sees it.
     *
     * <p>One seam and not five, because the five are one idea: a member of staff standing on a plot. Five
     * more arguments on a constructor that already takes thirteen is where a composition root stops being
     * readable, and the guard reads this interface to demand a verb, a node and a word for each.
     */
    @NullMarked
    public interface Verbs {

        /** Put the plot they are standing on back as the generator made it, photographing it first. */
        void reset(Player staff);

        /** Take a picture of it now, whoever owns it. */
        void snapshot(Player staff);

        /** Hand it to somebody else, with everything it holds. */
        void handOver(Player staff, String named);

        /** Take it back from its owner, leaving the build standing. */
        void delete(Player staff);

        /** Let go of a contest lock on it, or put the lock back. */
        void unlock(Player staff);
    }

    private final PlotLocations where;
    private final PlayerDirectory directory;
    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final PlotSnapshots snapshots;
    private final AbandonPlot abandon;
    private final ClaimedWalls walls;
    private final ContestFreeze freeze;
    private final Messages messages;
    private final Scheduler scheduler;
    private final Logger logger;

    public StaffBench(
            PlotLocations where,
            PlayerDirectory directory,
            PlotRepository plots,
            PlotWorlds worlds,
            PlotSnapshots snapshots,
            AbandonPlot abandon,
            ClaimedWalls walls,
            ContestFreeze freeze,
            Messages messages,
            Scheduler scheduler,
            Logger logger) {
        this.where = Objects.requireNonNull(where, "where");
        this.directory = Objects.requireNonNull(directory, "directory");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
        this.abandon = Objects.requireNonNull(abandon, "abandon");
        this.walls = Objects.requireNonNull(walls, "walls");
        this.freeze = Objects.requireNonNull(freeze, "freeze");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** The bench, for whoever wires the commands. */
    public Verbs verbs() {
        return new Verbs() {

            @Override
            public void reset(Player staff) {
                standingOn(
                        staff,
                        plot -> withTheWorld(staff, plot, world -> {
                            said(staff, plot, "reset");
                            messages.send(staff, Keys.ADMIN_BENCH_DONE, Text.placeholder("verb", "reset"));
                            snapshots.resetKeepingAPicture(staff, plot, world);
                        }));
            }

            @Override
            public void snapshot(Player staff) {
                standingOn(
                        staff,
                        plot -> withTheWorld(staff, plot, world -> {
                            said(staff, plot, "snapshot");
                            snapshots.take(staff, plot, world);
                        }));
            }

            @Override
            public void handOver(Player staff, String named) {
                standingOn(staff, plot -> scheduler.async(() -> hand(staff, plot, named)));
            }

            @Override
            public void delete(Player staff) {
                standingOn(staff, plot -> scheduler.async(() -> take(staff, plot)));
            }

            @Override
            public void unlock(Player staff) {
                standingOn(staff, plot -> scheduler.async(() -> letGoOf(staff, plot)));
            }
        };
    }

    /** Hand the plot to somebody else, with everything that is keyed to it. */
    private void hand(Player staff, PlotId plot, String named) {
        Optional<UUID> owner = directory.idOf(named);
        if (owner.isEmpty()) {
            messages.send(staff, Keys.PLOT_UNKNOWN_PLAYER, Text.placeholder("input", named));
            return;
        }
        Optional<Plot> held = plots.find(plot);
        if (held.isEmpty()) {
            messages.send(staff, Keys.PLOT_NOT_CLAIMED);
            return;
        }
        // Everything the plot was, under a new name. The ratings, the visits, the book, the tips and the
        // contest places are keyed to the plot and nothing here goes near them.
        plots.save(held.get().ownedBy(owner.get(), held.get().claimedAt()));
        said(staff, plot, "owner=" + owner.get());
        messages.send(
                staff,
                Keys.ADMIN_BENCH_HANDED_OVER,
                Text.placeholder("plot", plot.toString()),
                Text.placeholder("who", named));
    }

    /**
     * Take the plot back from its owner.
     *
     * <p>The row goes and the blocks stay. Deleting a plot and taking the build down are two decisions, and
     * a bench that did both would be a bench nobody dares use.
     */
    private void take(Player staff, PlotId plot) {
        Optional<Plot> held = plots.find(plot);
        if (held.isEmpty()) {
            messages.send(staff, Keys.PLOT_NOT_CLAIMED);
            return;
        }
        AbandonPlot.Outcome outcome = abandon.run(held.get().owner(), plot);
        if (!(outcome instanceof AbandonPlot.Outcome.Abandoned)) {
            messages.send(staff, Keys.ADMIN_BENCH_REFUSED, Text.placeholder("verb", "delete"));
            return;
        }
        walls.released(plot);
        said(staff, plot, "delete");
        messages.send(staff, Keys.ADMIN_BENCH_DONE, Text.placeholder("verb", "delete"));
    }

    /**
     * Let go of a contest lock, or put it back.
     *
     * <p>One word both ways. Somebody who has finished repairing a griefed entry types the same thing they
     * typed to start, which is one fewer word to remember at the moment they are least likely to.
     */
    private void letGoOf(Player staff, PlotId plot) {
        if (freeze.unlock(plot)) {
            said(staff, plot, "unlock");
            messages.send(staff, Keys.ADMIN_BENCH_UNLOCKED, Text.placeholder("plot", plot.toString()));
            return;
        }
        freeze.relock(plot);
        said(staff, plot, "relock");
        messages.send(staff, Keys.ADMIN_BENCH_RELOCKED, Text.placeholder("plot", plot.toString()));
    }

    /**
     * The plot they are standing on, read on the thread that owns them.
     *
     * <p>Every verb starts here, and none of them reads anything else before it: asking a player where they
     * are from the async lane is the one call Folia does not forgive.
     */
    private void standingOn(Player staff, java.util.function.Consumer<PlotId> then) {
        @Nullable Location at = staff.getLocation();
        @Nullable PlotId plot = at == null ? null : where.plotAt(at).orElse(null);
        if (plot == null) {
            messages.send(staff, Keys.PLOT_NOT_IN_A_PLOT);
            return;
        }
        then.accept(plot);
    }

    private void withTheWorld(Player staff, PlotId plot, java.util.function.Consumer<PlotWorldSpec> then) {
        Optional<PlotWorldSpec> world = worlds.find(plot.world());
        if (world.isEmpty()) {
            messages.send(staff, Keys.PLOT_NOT_A_PLOT_WORLD);
            return;
        }
        then.accept(world.get());
    }

    /**
     * Write down who did what to which plot.
     *
     * <p>Not a nicety. These are the verbs that take a build down and hand a plot to somebody else, and a
     * line in a log is the difference between an answer and a shrug.
     */
    private void said(Player staff, PlotId plot, String verb) {
        logger.info("event=staff_bench staff={} plot={} verb={}", staff.getName(), plot, verb);
    }
}
