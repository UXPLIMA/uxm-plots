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

@NullMarked
public final class ContestArchive {

    @FunctionalInterface
    public interface Camera {
        Optional<Integer> snapshot(
                PlotId plot,
                com.uxplima.plots.domain.PlotBounds piece,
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

    private final java.util.Map<PlotId, String> taking = new java.util.concurrent.ConcurrentHashMap<>();

    private final java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf;

    public ContestArchive(
            ArchiveRepository archive,
            ArchiveFiles files,
            Camera operations,
            PlotWorlds worlds,
            Scheduler scheduler,
            Clock clock,
            Logger logger) {
        this(archive, files, operations, worlds, scheduler, clock, logger, java.util.Set::of);
    }

    public ContestArchive(
            ArchiveRepository archive,
            ArchiveFiles files,
            Camera operations,
            PlotWorlds worlds,
            Scheduler scheduler,
            Clock clock,
            Logger logger,
            java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf) {
        this.squaresOf = Objects.requireNonNull(squaresOf, "squaresOf");
        this.archive = Objects.requireNonNull(archive, "archive");
        this.files = Objects.requireNonNull(files, "files");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public Optional<String> photographing(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return Optional.ofNullable(taking.get(plot));
    }

    public void keep(ContestSpec contest, List<ContestResult> places) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(places, "places");
        for (ContestResult result : places) {
            try {
                keepOne(contest, result);
            } catch (RuntimeException failed) {
                taking.remove(result.plot(), contest.id());
                logger.warn("event=archive_place_failed contest={} place={}", result.contest(), result.place(), failed);
            }
        }
    }

    private void keepOne(ContestSpec contest, ContestResult result) {
        if (archive.at(result.contest(), result.place()).isPresent()) {
            return;
        }
        Optional<PlotWorldSpec> world = worlds.find(result.plot().world());
        if (world.isEmpty()) {
            logger.warn(
                    "event=archive_world_missing contest={} place={} world={}",
                    result.contest(),
                    result.place(),
                    result.plot().world());
            return;
        }
        taking.put(result.plot(), contest.id());
        List<com.uxplima.plots.domain.PlotBounds> pieces = world.get()
                .grid()
                .piecesOf(squaresOf.apply(result.plot()).stream()
                        .map(PlotId::coordinates)
                        .toList());
        java.util.concurrent.atomic.AtomicReferenceArray<BlockSnapshot> taken =
                new java.util.concurrent.atomic.AtomicReferenceArray<>(pieces.size());
        java.util.concurrent.atomic.AtomicInteger left = new java.util.concurrent.atomic.AtomicInteger(pieces.size());
        java.util.concurrent.atomic.AtomicBoolean broken = new java.util.concurrent.atomic.AtomicBoolean();
        for (int index = 0; index < pieces.size(); index++) {
            int slot = index;
            Optional<Integer> started = operations.snapshot(
                    result.plot(), pieces.get(index), world.get(), snapshot -> taken.set(slot, snapshot), outcome -> {
                        if (!outcome.finished()) {
                            if (broken.compareAndSet(false, true)) {
                                taking.remove(result.plot(), contest.id());
                                logger.warn(
                                        "event=archive_unfinished contest={} place={}",
                                        result.contest(),
                                        result.place());
                            }
                            return;
                        }
                        if (left.decrementAndGet() == 0 && !broken.get()) {
                            taking.remove(result.plot(), contest.id());
                            write(contest, result, taken);
                        }
                    });
            if (started.isEmpty()) {
                broken.set(true);
                taking.remove(result.plot(), contest.id());
                return;
            }
        }
    }

    private void write(
            ContestSpec contest,
            ContestResult result,
            java.util.concurrent.atomic.AtomicReferenceArray<BlockSnapshot> taken) {
        scheduler.async(() -> {
            List<BlockSnapshot> pieces = new java.util.ArrayList<>(taken.length());
            for (int index = 0; index < taken.length(); index++) {
                pieces.add(Objects.requireNonNull(taken.get(index), "a finished piece has a picture"));
            }
            String name;
            try {
                name = files.keepSet(result.plot(), pieces, clock.instant());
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
