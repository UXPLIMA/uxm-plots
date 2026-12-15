package com.uxplima.plots.application;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class RevokeTrust {

    private final PlotRepository plots;

    public RevokeTrust(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    @NullMarked
    public sealed interface Outcome {

        record Revoked(Plot plot, UUID player) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotAllowed(Plot plot) implements Outcome {}

        record NotAMember(Plot plot, UUID player) implements Outcome {}

        record OwnerOnly(Plot plot, UUID player) implements Outcome {}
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
        if (!plot.may(actor, TrustGrade.SETTINGS)) {
            return new Outcome.NotAllowed(plot);
        }
        if (!plot.isMember(player)) {
            return new Outcome.NotAMember(plot, player);
        }
        if (plot.gradesOf(player).contains(TrustGrade.SETTINGS) && !plot.isOwner(actor)) {
            return new Outcome.OwnerOnly(plot, player);
        }
        Plot changed = plot.withMember(player, Set.of());
        plots.save(changed);
        return new Outcome.Revoked(changed, player);
    }
}
