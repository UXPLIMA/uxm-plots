package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class RequireOwner {

    private final PlotRepository plots;

    public RequireOwner(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    @NullMarked
    public sealed interface Outcome {

        record Allowed(Plot plot) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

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
