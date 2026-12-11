package com.uxplima.plots.adapter.inbound;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.adapter.outbound.snapshot.ArchiveFiles;
import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * Showing somebody a build that was kept, on ground set aside for looking at builds.
 *
 * <p>The archive keeps the blocks and nothing else. Putting them somewhere a player can walk into needs a
 * plot, and it must not be anybody's plot: a viewing copy pasted over somebody's house is the worst thing
 * this plugin could do, worse than any refusal, because the house is gone and the owner finds out later.
 *
 * <p>So the operator sets plots aside by name and this refuses to touch one that is claimed. Refuses, not
 * warns: a misconfigured setting must cost the viewing and never the build. The doctor says how many of the
 * set-aside plots are usable, which is the line an operator reads after they write the setting.
 *
 * <p>A lease is held in memory and lost on a restart, which is right. A viewing copy is not something worth
 * remembering: whatever is standing on a viewing plot after a restart is written over by the next person
 * who asks to look at something.
 */
@NullMarked
public final class ViewingPlots {

    /** One viewing plot, and who is looking at what on it. */
    private record Lease(UUID viewer, Instant until) {}

    private final ArchiveFiles files;
    private final PlotOperations operations;

    /**
     * Whether a contest has an entry on this plot.
     *
     * <p>A build on ground a contest handed out is claimed by nobody, so asking only for a claim let a viewing
     * copy be pasted over a contest entry on a pool the operator's set aside plots happened to overlap:
     * during building, or frozen while people voted on it.
     */
    private final java.util.function.Predicate<PlotId> entered;

    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final PlotTravel travel;
    private final Messages messages;
    private final Scheduler scheduler;
    private final Supplier<PluginSettings.Viewing> viewing;
    private final Clock clock;
    private final Logger logger;

    /** Which viewing plots are taken, and until when. Lost on a restart, which is the intention. */
    private final Map<PlotId, Lease> leases = new ConcurrentHashMap<>();

    public ViewingPlots(
            ArchiveFiles files,
            PlotOperations operations,
            PlotRepository plots,
            PlotWorlds worlds,
            PlotTravel travel,
            Messages messages,
            Scheduler scheduler,
            Supplier<PluginSettings.Viewing> viewing,
            Clock clock,
            Logger logger,
            java.util.function.Predicate<PlotId> entered) {
        this.entered = Objects.requireNonNull(entered, "entered");
        this.files = Objects.requireNonNull(files, "files");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.travel = Objects.requireNonNull(travel, "travel");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.viewing = Objects.requireNonNull(viewing, "viewing");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * Put a kept build on a viewing plot and take somebody to it.
     *
     * <p>Called from the async lane, because the first thing it does is read a file.
     */
    public void show(Player viewer, ArchivedBuild build) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(build, "build");

        // None set aside is not the same as none free right now: "try again in a minute" sent players back to a
        // button that could never work on this server.
        if (usable() == 0) {
            messages.send(viewer, Keys.PLOT_VIEWING_NONE_SET_ASIDE);
            return;
        }
        Optional<PlotId> free = take(viewer.getUniqueId());
        if (free.isEmpty()) {
            messages.send(viewer, Keys.PLOT_VIEWING_NONE_FREE);
            return;
        }
        PlotId onto = free.get();
        Optional<PlotWorldSpec> world = worlds.find(onto.world());
        if (world.isEmpty()) {
            // Set aside in a world this server does not run as a plot world. Handed back rather than held,
            // because a lease on a plot nothing can paste onto would take that plot out of the pool for good.
            leases.remove(onto);
            messages.send(viewer, Keys.PLOT_VIEWING_NONE_FREE);
            logger.warn("event=viewing_world_missing plot={}", onto);
            return;
        }
        List<BlockSnapshot> pieces;
        try {
            pieces = files.readSet(build.plot(), build.file()).orElse(null);
        } catch (IOException unreadable) {
            leases.remove(onto);
            logger.warn("event=archive_unreadable contest={} place={}", build.contest(), build.place(), unreadable);
            messages.send(viewer, Keys.PLOT_VIEWING_GONE);
            return;
        }
        if (pieces == null) {
            leases.remove(onto);
            logger.warn(
                    "event=archive_file_missing contest={} place={} file={}",
                    build.contest(),
                    build.place(),
                    build.file());
            messages.send(viewer, Keys.PLOT_VIEWING_GONE);
            return;
        }
        messages.send(viewer, Keys.PLOT_VIEWING_BUILDING);
        if (pieces.size() > 1) {
            // A merged winner is more ground than one viewing plot holds. The square it was entered from is
            // shown, and the viewer is told it is a part, rather than shown a part as though it were the build.
            messages.send(viewer, Keys.PLOT_VIEWING_PART);
        }
        paste(viewer, build, onto, world.get(), theEnteredSquare(build, pieces));
    }

    /**
     * The piece of a kept build that is the square it was entered from, or its first piece when that square's
     * world is no longer one this server runs.
     */
    private BlockSnapshot theEnteredSquare(ArchivedBuild build, List<BlockSnapshot> pieces) {
        return worlds.find(build.plot().world())
                .map(world -> world.grid().bounds(build.plot().coordinates()))
                .flatMap(square -> pieces.stream()
                        .filter(piece -> piece.bounds().equals(square))
                        .findFirst())
                .orElse(pieces.get(0));
    }

    /**
     * Put back every viewing plot whose time is up.
     *
     * <p>Runs on a timer. A lease that simply expired without the ground being cleared would leave the last
     * build standing until somebody else asked to see something, which on a quiet server is a build sitting
     * on a viewing plot for a week with nobody's name on it.
     */
    public void sweep() {
        Instant now = clock.instant();
        for (Map.Entry<PlotId, Lease> held : List.copyOf(leases.entrySet())) {
            if (held.getValue().until().isAfter(now)) {
                continue;
            }
            leases.remove(held.getKey());
            clear(held.getKey());
        }
    }

    /**
     * How many of the set-aside plots this plugin will actually use.
     *
     * <p>What the doctor reports, and the only line that tells an operator their setting is wrong. A plot
     * named here that somebody owns, or that sits in a world this server does not run, is silently not part
     * of the pool, and silence is what this number is for.
     */
    public int usable() {
        int count = 0;
        for (PlotId plot : viewing.get().plots()) {
            if (isSetAside(plot)) {
                count++;
            }
        }
        return count;
    }

    /** How many are being looked at right now. */
    public int busy() {
        return leases.size();
    }

    /**
     * Whether this plot is ground the plugin may write over.
     *
     * <p>**A claimed plot is never one.** Somebody owns it, they have built on it, and the operator naming
     * it here is a mistake rather than permission. The refusal is silent to the player and loud in the
     * doctor, because the player did nothing wrong and the operator did. <b>Nor is a contest entry</b>,
     * which on handed out ground is claimed by nobody and is somebody's build all the same.
     */
    private boolean isSetAside(PlotId plot) {
        return plots.find(plot).isEmpty()
                && !entered.test(plot)
                && worlds.find(plot.world()).isPresent();
    }

    /** The next viewing plot nobody is using, leased to this viewer. */
    private Optional<PlotId> take(UUID viewer) {
        Instant until = clock.instant().plus(viewing.get().hold());
        for (PlotId plot : viewing.get().plots()) {
            if (!isSetAside(plot)) {
                continue;
            }
            Lease got = leases.compute(plot, (key, held) -> {
                if (held != null
                        && held.until().isAfter(clock.instant())
                        && !held.viewer().equals(viewer)) {
                    return held;
                }
                return new Lease(viewer, until);
            });
            if (got.viewer().equals(viewer)) {
                return Optional.of(plot);
            }
        }
        return Optional.empty();
    }

    /**
     * Clear the ground, then put the build down, then take the viewer there.
     *
     * <p>In that order and waiting each time. A paste over whatever was standing there would leave the last
     * build's walls poking through this one, because a plan that says nothing about a block leaves it.
     */
    private void paste(Player viewer, ArchivedBuild build, PlotId onto, PlotWorldSpec world, BlockSnapshot kept) {
        operations.reset(onto, world, false, cleared -> {
            if (!cleared.finished()) {
                messages.send(viewer, Keys.PLOT_VIEWING_GONE);
                return;
            }
            operations.show(onto, world, kept, shown -> {
                if (!shown.finished()) {
                    messages.send(viewer, Keys.PLOT_VIEWING_GONE);
                    return;
                }
                messages.send(
                        viewer,
                        Keys.PLOT_VIEWING_READY,
                        Text.placeholder("contest", build.contestName()),
                        Text.placeholder(
                                "minutes", String.valueOf(viewing.get().hold().toMinutes())));
                scheduler.async(() -> travel.goToPlot(viewer, onto));
            });
        });
    }

    /** Put a viewing plot back the way the generator made it. */
    private void clear(PlotId plot) {
        worlds.find(plot.world())
                .ifPresent(world -> operations.reset(plot, world, false, outcome -> {
                    if (!outcome.finished()) {
                        logger.warn("event=viewing_not_cleared plot={}", plot);
                    }
                }));
    }

    /** Every viewing plot the operator named that this plugin will not use, which the doctor names. */
    public List<PlotId> refused() {
        List<PlotId> found = new ArrayList<>();
        for (PlotId plot : viewing.get().plots()) {
            if (!isSetAside(plot)) {
                found.add(plot);
            }
        }
        return List.copyOf(found);
    }
}
