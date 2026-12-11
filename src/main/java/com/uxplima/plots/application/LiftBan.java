package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Letting somebody back in.
 *
 * <p>It gives nothing back. A ban took them off the member list, and lifting it does not put them on it
 * again: an owner who wants them building says so, and an owner who only wanted to stop an argument gets
 * what they asked for.
 */
@NullMarked
public final class LiftBan {

    private final PlotRepository plots;

    public LiftBan(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** They may come in again. */
        record Lifted(Plot plot, UUID player) implements Outcome {}

        /** Nobody owns this plot. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** Only the owner decides who is not welcome. */
        record NotTheOwner(Plot plot) implements Outcome {}

        /** They were never banned. */
        record NotBanned(Plot plot, UUID player) implements Outcome {}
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
