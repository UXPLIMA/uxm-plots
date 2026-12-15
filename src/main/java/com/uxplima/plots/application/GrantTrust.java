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
public final class GrantTrust {

    private final PlotRepository plots;

    public GrantTrust(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    @NullMarked
    public sealed interface Outcome {

        record Granted(Plot plot, UUID player, Set<TrustGrade> grades) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotAllowed(Plot plot) implements Outcome {}

        record TheOwner(Plot plot) implements Outcome {}

        record OwnerOnlyGrade(Plot plot, TrustGrade grade) implements Outcome {}

        record Banned(Plot plot, UUID player) implements Outcome {}
    }

    public Outcome run(UUID actor, PlotId id, UUID player, Set<TrustGrade> grades) {
        return plots.locked(Objects.requireNonNull(id, "id"), () -> runHeld(actor, id, player, grades));
    }

    private Outcome runHeld(UUID actor, PlotId id, UUID player, Set<TrustGrade> grades) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(grades, "grades");

        var held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        if (!plot.may(actor, TrustGrade.SETTINGS)) {
            return new Outcome.NotAllowed(plot);
        }
        if (plot.isOwner(player)) {
            return new Outcome.TheOwner(plot);
        }
        if (plot.isBanned(player)) {
            return new Outcome.Banned(plot, player);
        }
        if (grades.contains(TrustGrade.SETTINGS) && !plot.isOwner(actor)) {
            return new Outcome.OwnerOnlyGrade(plot, TrustGrade.SETTINGS);
        }
        Plot changed = plot.withMember(player, grades);
        plots.save(changed);
        return new Outcome.Granted(changed, player, grades);
    }
}
