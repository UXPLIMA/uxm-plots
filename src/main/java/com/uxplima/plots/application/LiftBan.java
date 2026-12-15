package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class LiftBan {

    private final PlotRepository plots;

    public LiftBan(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    @NullMarked
    public sealed interface Outcome {

        record Lifted(Plot plot, UUID player) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotTheOwner(Plot plot) implements Outcome {}

        record NotBanned(Plot plot, UUID player) implements Outcome {}
    }

    public Outcome run(UUID actor, PlotId id, UUID player) {
        return plots.locked(Objects.requireNonNull(id, "id"), () -> runHeld(actor, id, player));
    }

    private Outcome runHeld(UUID actor, PlotId id, UUID player) {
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
        if (!plot.isBanned(player)) {
            return new Outcome.NotBanned(plot, player);
        }
        Plot changed = plot.withoutBan(player);
        plots.save(changed);
        return new Outcome.Lifted(changed, player);
    }
}
