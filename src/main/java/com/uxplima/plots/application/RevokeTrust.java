package com.uxplima.plots.application;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import org.jspecify.annotations.NullMarked;

/**
 * Taking somebody off the member list.
 *
 * <p>It is a separate use case from the grant even though the domain does both with one call, because the
 * two refusals are different: granting to a banned player is a mistake worth naming, and revoking from
 * somebody who was never there is a different mistake worth naming.
 */
@NullMarked
public final class RevokeTrust {

    private final PlotRepository plots;

    public RevokeTrust(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** They are off the list. */
        record Revoked(Plot plot, UUID player) implements Outcome {}

        /** Nobody owns this plot. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** The player asking may not change the member list. */
        record NotAllowed(Plot plot) implements Outcome {}

        /** They were never on it. */
        record NotAMember(Plot plot, UUID player) implements Outcome {}

        /** A member holding settings may not take away a member the owner trusted with settings. */
        record OwnerOnly(Plot plot, UUID player) implements Outcome {}
    }

    public Outcome run(UUID actor, PlotId id, UUID player) {
        // Under the plot's lock, so two changes to one plot in the same moment cannot both read it
        // before either writes and the second write the first one away.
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
