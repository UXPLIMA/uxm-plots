package com.uxplima.plots.application;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotLimits;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ClaimPlot {

    private final PlotWorlds worlds;
    private final PlotRepository plots;
    private final PlotLimits limits;
    private final Clock clock;

    public ClaimPlot(PlotWorlds worlds, PlotRepository plots, PlotLimits limits, Clock clock) {
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.limits = Objects.requireNonNull(limits, "limits");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @NullMarked
    public sealed interface Outcome {

        record Claimed(Plot plot) implements Outcome {}

        record NotAPlotWorld(String world) implements Outcome {}

        record AlreadyClaimed(Plot plot) implements Outcome {}

        record WorldLimitReached(String world, int limit) implements Outcome {}

        record TotalLimitReached(int limit) implements Outcome {}
    }

    public Outcome run(UUID player, PlotId id) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(id, "id");

        var world = worlds.find(id.world());
        if (world.isEmpty()) {
            return new Outcome.NotAPlotWorld(id.world());
        }
        var taken = plots.find(id);
        if (taken.isPresent()) {
            return new Outcome.AlreadyClaimed(taken.get());
        }
        int worldLimit = limits.inWorld(player, id.world());
        if (worldLimit > 0 && plots.countIn(player, id.world()) >= worldLimit) {
            return new Outcome.WorldLimitReached(id.world(), worldLimit);
        }
        int totalLimit = limits.everywhere(player);
        if (totalLimit > 0 && plots.countEverywhere(player) >= totalLimit) {
            return new Outcome.TotalLimitReached(totalLimit);
        }
        Plot claimed = Plot.claimedBy(id, player, clock.instant(), world.get().visitPolicy());
        plots.save(claimed);
        return new Outcome.Claimed(claimed);
    }
}
