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

@NullMarked
public final class StaffBench {

    @NullMarked
    public interface Verbs {

        void reset(Player staff);

        void snapshot(Player staff);

        void handOver(Player staff, String named);

        void delete(Player staff);

        void unlock(Player staff);

        void endPhase(org.bukkit.command.CommandSender staff, String contest);

        void redstone(Player staff);
    }

    private final PlotLocations where;
    private final PlayerDirectory directory;
    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final PlotSnapshots snapshots;
    private final AbandonPlot abandon;

    private final java.util.function.BiConsumer<UUID, PlotId> unmerge;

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

    public Verbs verbs() {
        return new Verbs() {

            @Override
            public void reset(Player staff) {
                standingOn(
                        staff,
                        plot -> withTheWorld(staff, plot, world -> {
                            said(staff, plot, "reset");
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
        unmerge.accept(held.get().owner(), plot);
        plots.save(held.get().ownedBy(owner.get(), held.get().claimedAt()));
        said(staff, plot, "owner=" + owner.get());
        messages.send(
                staff,
                Keys.ADMIN_BENCH_HANDED_OVER,
                Text.placeholder("plot", plot.toString()),
                Text.placeholder("who", named));
    }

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

    private void letGoOf(Player staff, PlotId plot) {
        if (freeze.unlock(plot)) {
            said(staff, plot, "unlock");
            messages.send(staff, Keys.ADMIN_BENCH_UNLOCKED, Text.placeholder("plot", plot.toString()));
            return;
        }
        if (!freeze.relock(plot)) {
            messages.send(staff, Keys.ADMIN_BENCH_NOT_LOCKED, Text.placeholder("plot", plot.toString()));
            return;
        }
        said(staff, plot, "relock");
        messages.send(staff, Keys.ADMIN_BENCH_RELOCKED, Text.placeholder("plot", plot.toString()));
    }

    private void switchOn(Player staff, PlotId plot) {
        if (switchOn.test(plot)) {
            said(staff, plot, "redstone");
            messages.send(staff, Keys.ADMIN_BENCH_REDSTONE_ON, Text.placeholder("plot", plot.toString()));
            return;
        }
        messages.send(staff, Keys.ADMIN_BENCH_REDSTONE_RUNNING, Text.placeholder("plot", plot.toString()));
    }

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

    private void said(Player staff, @Nullable PlotId plot, String verb) {
        logger.info("event=staff_bench staff={} plot={} verb={}", staff.getName(), plot, verb);
    }
}
