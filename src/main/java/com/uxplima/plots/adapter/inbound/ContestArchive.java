package com.uxplima.plots.adapter.inbound;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.adapter.outbound.snapshot.ArchiveFiles;
import com.uxplima.plots.application.port.ArchiveRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import com.uxplima.plots.domain.contest.ContestResult;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * Taking a picture of what won, at the moment judging closes.
 *
 * <p>A contest ends and the plot goes back to being a plot: its owner builds on it, sells it, resets it or
 * stops logging in and has it taken back. Every one of those destroys the build that won, and a hall of
 * fame that pointed at the plot would be a hall of fame full of empty ground.
 *
 * <p>So the picture is taken here and kept somewhere the plot cannot reach. It is taken as soon as the
 * settlement notices the contest is over. That used to be a race against the owner picking up a pickaxe,
 * because the entry unfroze the moment judging closed. The freeze now holds a closed run until it is
 * settled, and holds a plot for as long as this is photographing it.
 *
 * <p>Only the places the contest actually gave out. A contest with a ladder three deep archives three
 * builds, and a server that runs one a week for five years keeps about a thousand: small enough that
 * nothing here caps anything, which matters, because a cap on an archive is a cap that eventually deletes
 * the build somebody wanted.
 */
@NullMarked
public final class ContestArchive {

    /**
     * Taking the picture: the work queue's snapshot, as a seam.
     *
     * <p>So what the archive holds and when it lets go can be proved without a world. The freeze leans on
     * that hold, and a hold that was never let go would be a winning build frozen for good.
     */
    @FunctionalInterface
    public interface Camera {
        Optional<Integer> snapshot(
                PlotId plot,
                PlotWorldSpec world,
                java.util.function.Consumer<BlockSnapshot> whenTaken,
                java.util.function.Consumer<com.uxplima.plots.adapter.outbound.work.PlotWorkQueue.Outcome> whenDone);
    }

    private final ArchiveRepository archive;
    private final ArchiveFiles files;
    private final Camera operations;
    private final PlotWorlds worlds;
    private final Scheduler scheduler;
    private final Clock clock;
    private final Logger logger;

    /**
     * The plots being photographed right now, and for which contest.
     *
     * <p>Asked by the freeze, which holds a plot until its picture is taken. Held only for the length of a
     * picture, so it is empty again a few ticks after a contest settles.
     */
    private final java.util.Map<PlotId, String> taking = new java.util.concurrent.ConcurrentHashMap<>();

    public ContestArchive(
            ArchiveRepository archive,
            ArchiveFiles files,
            Camera operations,
            PlotWorlds worlds,
            Scheduler scheduler,
            Clock clock,
            Logger logger) {
        this.archive = Objects.requireNonNull(archive, "archive");
        this.files = Objects.requireNonNull(files, "files");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Which contest is having this plot photographed, while the picture is being taken. */
    public Optional<String> photographing(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return Optional.ofNullable(taking.get(plot));
    }

    /** Keep every place a contest gave out. */
    public void keep(ContestSpec contest, List<ContestResult> places) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(places, "places");
        for (ContestResult result : places) {
            keepOne(contest, result);
        }
    }

    private void keepOne(ContestSpec contest, ContestResult result) {
        if (archive.at(result.contest(), result.place()).isPresent()) {
            // Already kept. Asked before the blocks are walked rather than after, because walking a plot
            // costs a region a lot more than reading a map does.
            return;
        }
        Optional<PlotWorldSpec> world = worlds.find(result.plot().world());
        if (world.isEmpty()) {
            // The world the build stood in is gone from the configuration. There is nothing to photograph
            // and nothing anybody can do about it, so it is said out loud and the row is not written: a row
            // pointing at a file that was never written is worse than no row.
            logger.warn(
                    "event=archive_world_missing contest={} place={} world={}",
                    result.contest(),
                    result.place(),
                    result.plot().world());
            return;
        }
        // Held before the picture is asked for, and let go once the blocks are read, whether or not it
        // finished: the freeze keeps the build still for exactly as long as it is being looked at.
        taking.put(result.plot(), contest.id());
        Optional<Integer> started =
                operations.snapshot(result.plot(), world.get(), taken -> write(contest, result, taken), outcome -> {
                    taking.remove(result.plot(), contest.id());
                    if (!outcome.finished()) {
                        logger.warn("event=archive_unfinished contest={} place={}", result.contest(), result.place());
                    }
                });
        if (started.isEmpty()) {
            taking.remove(result.plot(), contest.id());
        }
    }

    /**
     * Write the file, then the row.
     *
     * <p>That order and not the other. A row written first would point at a file that a failed write never
     * made, and the archive's one promise is that every row has a build behind it.
     */
    private void write(ContestSpec contest, ContestResult result, BlockSnapshot taken) {
        scheduler.async(() -> {
            String name;
            try {
                name = files.keep(result.plot(), taken, clock.instant());
            } catch (IOException unwritable) {
                logger.warn(
                        "event=archive_unwritable contest={} place={}", result.contest(), result.place(), unwritable);
                return;
            }
            archive.keep(new ArchivedBuild(
                    result.contest(),
                    contest.name(),
                    result.place(),
                    result.plot(),
                    result.builders(),
                    result.team().orElse(null),
                    result.score(),
                    clock.instant(),
                    name));
        });
    }
}
