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

/**
 * Taking a plot.
 *
 * <p>Four things can stop it and each one is its own answer, because each one needs a different sentence
 * from the plugin. A player standing on a road wants to be told to step onto a plot; a player at their
 * limit wants to know the number; a player standing on somebody else's build wants to know whose it is.
 * One "cannot claim" for all of them is what makes a plugin feel broken.
 *
 * <p>The order is deliberate: the world first, because it is the cheapest check and the most common
 * mistake, then whether the plot is taken, then the two limits. The limits are last because they are the
 * only ones that read the storage twice.
 */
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

    /** What happened. Sealed, so a new answer cannot be added without every caller handling it. */
    @NullMarked
    public sealed interface Outcome {

        /** The plot is theirs. */
        record Claimed(Plot plot) implements Outcome {}

        /** This world is not one of ours, so there is nothing here to claim. */
        record NotAPlotWorld(String world) implements Outcome {}

        /** Somebody already has it. */
        record AlreadyClaimed(Plot plot) implements Outcome {}

        /** They hold as many as this world allows. */
        record WorldLimitReached(String world, int limit) implements Outcome {}

        /** They hold as many as they may hold anywhere. */
        record TotalLimitReached(int limit) implements Outcome {}
    }

    /** Claim {@code id} for {@code player}, and say what happened. */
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
        // Behind the gate this world starts its plots behind, rather than behind the plainest one there
        // is. A staff world that wanted nobody arriving unannounced would otherwise have every new plot
        // open for as long as it took its owner to notice.
        Plot claimed = Plot.claimedBy(id, player, clock.instant(), world.get().visitPolicy());
        plots.save(claimed);
        return new Outcome.Claimed(claimed);
    }
}
