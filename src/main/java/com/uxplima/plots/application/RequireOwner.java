package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Whether a player may do something only an owner may do.
 *
 * <p>It writes nothing. Resetting a plot, taking a snapshot of it and putting one back are blocks rather
 * than rows, and the blocks are the adapter's work, so this use case exists only to answer the one question
 * that is a rule: whose plot is it.
 *
 * <p>Only the owner, for all three. A member with every grade still may not, because each of them destroys
 * or hands out what everybody else built, and that is the owner's to decide the same way abandoning it is.
 *
 * <p>One use case rather than three of the same shape. The rule is one rule, and three copies of it are
 * three places for it to drift.
 */
@NullMarked
public final class RequireOwner {

    private final PlotRepository plots;

    public RequireOwner(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** It may go ahead, and this is the plot. */
        record Allowed(Plot plot) implements Outcome {}

        /** Nobody owns this plot, so there is nothing of anybody's to put back. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** They are not the owner. */
        record NotTheOwner(Plot plot) implements Outcome {}
    }

    public Outcome run(UUID actor, PlotId id) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(id, "id");
        var held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        return plot.isOwner(actor) ? new Outcome.Allowed(plot) : new Outcome.NotTheOwner(plot);
    }
}
