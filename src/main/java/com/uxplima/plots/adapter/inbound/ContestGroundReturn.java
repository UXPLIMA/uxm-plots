package com.uxplima.plots.adapter.inbound;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.VisitPolicy;
import com.uxplima.plots.domain.contest.Afterwards;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.FreshPlots;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

@NullMarked
public final class ContestGroundReturn {

    @FunctionalInterface
    public interface Ground {
        void reset(PlotId plot, PlotWorldSpec world, java.util.function.Consumer<Boolean> finished);
    }

    private final ContestEntryRepository entries;
    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final Ground operations;
    private final Clock clock;
    private final Logger logger;

    public ContestGroundReturn(
            ContestEntryRepository entries,
            PlotRepository plots,
            PlotWorlds worlds,
            Ground operations,
            Clock clock,
            Logger logger) {
        this.entries = Objects.requireNonNull(entries, "entries");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void settle(ContestSpec contest) {
        Objects.requireNonNull(contest, "contest");
        FreshPlots pool = contest.ground().orElse(null);
        if (pool == null) {
            return;
        }
        for (ContestEntry entry : List.copyOf(entries.of(contest.id()))) {
            if (!pool.holds(entry.plot())) {
                continue;
            }
            if (pool.afterwards() == Afterwards.LEAVE_WITH_THE_ENTRANT) {
                leave(entry);
            } else {
                clear(entry.plot());
            }
        }
    }

    private void leave(ContestEntry entry) {
        if (plots.find(entry.plot()).isPresent()) {
            logger.warn("event=contest_ground_already_claimed contest={} plot={}", entry.contest(), entry.plot());
            return;
        }
        UUID keeper = entry.enteredBy()
                .orElseGet(() -> entry.builders().stream()
                        .min(java.util.Comparator.comparing(UUID::toString))
                        .orElseThrow());
        Plot given = Plot.claimedBy(
                entry.plot(),
                keeper,
                clock.instant(),
                worlds.find(entry.plot().world())
                        .map(PlotWorldSpec::visitPolicy)
                        .orElse(VisitPolicy.DEFAULT));
        for (UUID member : entry.builders()) {
            if (!member.equals(keeper)) {
                given = given.withMember(member, java.util.Set.of(com.uxplima.plots.domain.TrustGrade.BUILD));
            }
        }
        plots.save(given);
    }

    private void clear(PlotId plot) {
        if (plots.find(plot).isPresent()) {
            logger.warn("event=contest_ground_already_claimed plot={}", plot);
            return;
        }
        Optional<PlotWorldSpec> world = worlds.find(plot.world());
        if (world.isEmpty()) {
            logger.warn("event=contest_ground_world_missing plot={}", plot);
            return;
        }
        operations.reset(plot, world.get(), finished -> {
            if (!Boolean.TRUE.equals(finished)) {
                logger.warn("event=contest_ground_not_cleared plot={}", plot);
            }
        });
    }
}
