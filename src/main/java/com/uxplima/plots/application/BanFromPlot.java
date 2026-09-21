package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Keeping somebody off your plot.
 *
 * <p>A ban is stronger than taking a grade away: it beats every grade they hold, it takes them off the
 * member list, and it stops them teleporting in. That is what an owner means when they ban somebody, and a
 * product that only stopped them building would be a product whose ban does not work.
 *
 * <p>Only the owner may do it. A member with settings may hand out grades, but deciding who is not welcome
 * is a different thing from deciding who may build, and an owner who came back to find their friend banned
 * by another member would be right to be angry.
 */
@NullMarked
public final class BanFromPlot {

    private final PlotRepository plots;

    public BanFromPlot(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** They are out. */
        record Banned(Plot plot, UUID player) implements Outcome {}

        /** Nobody owns this plot. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** Only the owner decides who is not welcome. */
        record NotTheOwner(Plot plot) implements Outcome {}

        /** The owner cannot ban themselves. */
        record TheOwner(Plot plot) implements Outcome {}

        /** They were already banned. */
        record AlreadyBanned(Plot plot, UUID player) implements Outcome {}
    }

    public Outcome run(UUID actor, PlotId id, UUID player) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(player, "player");

        var held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        if (!plot.isOwner(actor)) {
            return new Outcome.NotTheOwner(plot);
        }
        if (plot.isOwner(player)) {
            return new Outcome.TheOwner(plot);
        }
        if (plot.isBanned(player)) {
            return new Outcome.AlreadyBanned(plot, player);
        }
        Plot changed = plot.withBan(player);
        plots.save(changed);
        return new Outcome.Banned(changed, player);
    }
}
