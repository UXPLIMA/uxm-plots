package com.uxplima.plots.adapter.inbound;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlayerDirectory;
import com.uxplima.plots.adapter.outbound.PhaseWords;
import com.uxplima.plots.adapter.outbound.snapshot.PlotSnapshots;
import com.uxplima.plots.application.AbandonPlot;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestSchedule;
import com.uxplima.plots.domain.contest.ContestSpec;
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

        /**
         * End the phase a contest is in. A command sender rather than a player: a contest is not anywhere, so
         * the console and a scheduled command may end a phase too.
         */
        void endPhase(org.bukkit.command.CommandSender staff, String contest);

        /** Switch its redstone back on before the pause runs out, once what was running is fixed. */
        void redstone(Player staff);
    }

    private final PlotLocations where;
    private final PlayerDirectory directory;
    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final PlotSnapshots snapshots;
    private final AbandonPlot abandon;

    /**
     * Told to break up whatever group holds a plot before it is handed to somebody else.
     *
     * <p>A merge answers every question about a member with its root's plot. Handing one member of a group
     * to somebody wrote their name on its row and changed nothing anybody reads: the plot still answered as
     * the old owner's root, and the group now held two people's land.
     */
    private final java.util.function.BiConsumer<UUID, PlotId> unmerge;

    /**
     * Switches a plot's redstone back on, answering whether it was off.
     *
     * <p>A pause runs out by itself, and the member of staff who has just taken a lag machine apart should
     * not have to wait for it to find out whether the plot's honest machines work.
     */
    private final java.util.function.Predicate<PlotId> switchOn;

    private final ClaimedWalls walls;
    private final ContestFreeze freeze;
    private final com.uxplima.plots.adapter.outbound.contest.ContestFiles contests;
    private final com.uxplima.plots.adapter.outbound.contest.ContestSheet sheet;
    private final java.time.Clock clock;
    private final java.time.ZoneId zone;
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
            com.uxplima.plots.adapter.outbound.contest.ContestFiles contests,
            com.uxplima.plots.adapter.outbound.contest.ContestSheet sheet,
            java.time.Clock clock,
            java.time.ZoneId zone,
            Messages messages,
            Scheduler scheduler,
            Logger logger,
            java.util.function.BiConsumer<UUID, PlotId> unmerge,
            java.util.function.Predicate<PlotId> switchOn) {
        this.unmerge = Objects.requireNonNull(unmerge, "unmerge");
        this.switchOn = Objects.requireNonNull(switchOn, "switchOn");
        this.where = Objects.requireNonNull(where, "where");
        this.directory = Objects.requireNonNull(directory, "directory");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
        this.abandon = Objects.requireNonNull(abandon, "abandon");
        this.walls = Objects.requireNonNull(walls, "walls");
        this.freeze = Objects.requireNonNull(freeze, "freeze");
        this.contests = Objects.requireNonNull(contests, "contests");
        this.sheet = Objects.requireNonNull(sheet, "sheet");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.zone = Objects.requireNonNull(zone, "zone");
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
                            // No "done" here. The reset has not started yet, and the snapshot runner says how
                            // it went once it has: a line saying it is done, sent first, is the one that lies
                            // on the run the picture could not be taken.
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

            @Override
            public void endPhase(org.bukkit.command.CommandSender staff, String contest) {
                scheduler.async(() -> endThePhase(staff, contest));
            }

            @Override
            public void redstone(Player staff) {
                standingOn(staff, plot -> scheduler.async(() -> switchOn(staff, plot)));
            }
        };
    }

    /** Hand the plot to somebody else, with everything that is keyed to it. */
    private void hand(Player staff, PlotId plot, String named) {
        Optional<UUID> owner = directory.idOf(named);
        if (owner.isEmpty()) {
            messages.send(staff, Keys.PLOT_UNKNOWN_PLAYER, Text.placeholder("name", named));
            return;
        }
        Optional<Plot> held = plots.find(plot);
        if (held.isEmpty()) {
            messages.send(staff, Keys.PLOT_NOT_CLAIMED);
            return;
        }
        // Everything the plot was, under a new name. The ratings, the visits, the book, the tips and the
        // contest places are keyed to the plot and nothing here goes near them.
        unmerge.accept(held.get().owner(), plot);
        plots.save(held.get().ownedBy(owner.get(), held.get().claimedAt()));
        said(staff, plot, "owner=" + owner.get());
        messages.send(
                staff,
                Keys.ADMIN_BENCH_HANDED_OVER,
                Text.placeholder("plot", plot.toString()),
                Text.placeholder("who", named));
    }

    /**
     * Take the plot back from its owner, once a picture of the build is on disk.
     *
     * <p>The row goes and the blocks stay. Deleting a plot and taking the build down are two decisions, and
     * a bench that did both would be a bench nobody dares use.
     *
     * <p>Photographed first, which is requirement twenty six: a picture before any delete. The blocks stay,
     * but whoever claims the square next holds them at once and can take the build down by hand before any
     * reset photographs it. A picture that cannot be written leaves the plot with its owner.
     */
    private void take(Player staff, PlotId plot) {
        Optional<Plot> held = plots.find(plot);
        if (held.isEmpty()) {
            messages.send(staff, Keys.PLOT_NOT_CLAIMED);
            return;
        }
        UUID owner = held.get().owner();
        withTheWorld(
                staff,
                plot,
                world -> snapshots.takeQuietly(
                        plot,
                        world,
                        () -> takeBack(staff, plot, owner),
                        () -> messages.send(staff, Keys.ADMIN_BENCH_NOT_PHOTOGRAPHED)));
    }

    /** The taking back itself, asked of the owner the bench saw, so an owner changed meanwhile is refused. */
    private void takeBack(Player staff, PlotId plot, UUID owner) {
        AbandonPlot.Outcome outcome = abandon.run(owner, plot);
        if (!(outcome instanceof AbandonPlot.Outcome.Abandoned)) {
            messages.send(staff, Keys.ADMIN_BENCH_NOT_TAKEN_BACK);
            return;
        }
        walls.released(plot);
        said(staff, plot, "delete");
        messages.send(staff, Keys.ADMIN_BENCH_TAKEN_BACK);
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
        if (!freeze.relock(plot)) {
            // Neither held by a contest nor let go by hand. Saying it was locked again told staff a lock
            // stood on a plot no contest was holding.
            messages.send(staff, Keys.ADMIN_BENCH_NOT_LOCKED, Text.placeholder("plot", plot.toString()));
            return;
        }
        said(staff, plot, "relock");
        messages.send(staff, Keys.ADMIN_BENCH_RELOCKED, Text.placeholder("plot", plot.toString()));
    }

    /** Switch a plot's redstone back on, or say it was never off. */
    private void switchOn(Player staff, PlotId plot) {
        if (switchOn.test(plot)) {
            said(staff, plot, "redstone");
            messages.send(staff, Keys.ADMIN_BENCH_REDSTONE_ON, Text.placeholder("plot", plot.toString()));
            return;
        }
        messages.send(staff, Keys.ADMIN_BENCH_REDSTONE_RUNNING, Text.placeholder("plot", plot.toString()));
    }

    /**
     * End the phase a contest is in.
     *
     * <p><b>A phase is not a thing that can be ended.</b> It is read off the clock: which one a contest is
     * in is decided by four numbers in its file and the time of day, and there is nowhere to write "this
     * one is over". So ending one is moving the clock the contest is read against, which the schedule
     * works out and this writes back as one number.
     *
     * <p>Written to the file rather than held in memory, unlike the lock above, because the two are
     * different in kind: a lock lifted is a decision about this afternoon, and a phase ended is the
     * contest's own schedule from now on. A server restarted an hour later must not put the phase back.
     */
    private void endThePhase(org.bukkit.command.CommandSender staff, String contest) {
        Optional<ContestSpec> held = contests.find(contest);
        if (held.isEmpty()) {
            messages.send(staff, Keys.ADMIN_BENCH_NO_SUCH_CONTEST, Text.placeholder("input", contest));
            return;
        }
        Optional<ContestSchedule> ended = held.get().schedule().endingThePhaseNow(clock.instant());
        if (ended.isEmpty()) {
            messages.send(staff, Keys.ADMIN_BENCH_PHASE_NOT_ENDED);
            return;
        }
        if (!sheet.write(
                held.get().id(),
                java.util.List.of("schedule", "announced-at"),
                LocalDateTime.ofInstant(ended.get().announcedAt(), zone).toString())) {
            messages.send(staff, Keys.ADMIN_BENCH_PHASE_NOT_ENDED);
            return;
        }
        contests.reload();
        // A contest is not on a plot, so the line names the contest rather than writing plot=null.
        logger.info(
                "event=staff_bench staff={} contest={} verb=phase-end",
                staff.getName(),
                held.get().id());
        messages.send(
                staff,
                Keys.ADMIN_BENCH_PHASE_ENDED,
                Text.placeholder("contest", held.get().name()),
                Text.placeholder("phase", PhaseWords.of(held.get().phaseAt(clock.instant()), messages, staff)));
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
    private void said(Player staff, @Nullable PlotId plot, String verb) {
        logger.info("event=staff_bench staff={} plot={} verb={}", staff.getName(), plot, verb);
    }
}
