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

@NullMarked
public final class ViewingPlots {

    private record Lease(UUID viewer, Instant until) {}

    private final ArchiveFiles files;
    private final PlotOperations operations;

    private final java.util.function.Predicate<PlotId> entered;

    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final PlotTravel travel;
    private final Messages messages;
    private final Scheduler scheduler;
    private final Supplier<PluginSettings.Viewing> viewing;
    private final Clock clock;
    private final Logger logger;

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

    public void show(Player viewer, ArchivedBuild build) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(build, "build");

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
            messages.send(viewer, Keys.PLOT_VIEWING_PART);
        }
        paste(viewer, build, onto, world.get(), theEnteredSquare(build, pieces));
    }

    private BlockSnapshot theEnteredSquare(ArchivedBuild build, List<BlockSnapshot> pieces) {
        return worlds.find(build.plot().world())
                .map(world -> world.grid().bounds(build.plot().coordinates()))
                .flatMap(square -> pieces.stream()
                        .filter(piece -> piece.bounds().equals(square))
                        .findFirst())
                .orElse(pieces.get(0));
    }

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

    public int usable() {
        int count = 0;
        for (PlotId plot : viewing.get().plots()) {
            if (isSetAside(plot)) {
                count++;
            }
        }
        return count;
    }

    public int busy() {
        return leases.size();
    }

    private boolean isSetAside(PlotId plot) {
        return plots.find(plot).isEmpty()
                && !entered.test(plot)
                && worlds.find(plot.world()).isPresent();
    }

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

    private void clear(PlotId plot) {
        worlds.find(plot.world())
                .ifPresent(world -> operations.reset(plot, world, false, outcome -> {
                    if (!outcome.finished()) {
                        logger.warn("event=viewing_not_cleared plot={}", plot);
                    }
                }));
    }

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
