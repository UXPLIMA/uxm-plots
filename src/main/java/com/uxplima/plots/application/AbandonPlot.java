package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Giving a plot back.
 *
 * <p>This use case only takes the row away. What happens to the blocks is a separate decision and a
 * separate piece of work: it runs in batches, it can take a while on a large plot, and a player whose
 * command returned before it finished should still see it happen. Keeping the two apart is also what lets
 * a server turn the wipe off and hand the build over as it stands.
 *
 * <p>Only the owner may do it. A member with every grade still may not, because abandoning destroys what
 * everybody else built and that is the owner's to decide.
 */
@NullMarked
public final class AbandonPlot {

    private final PlotRepository plots;

    public AbandonPlot(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** It is free again, and these are the blocks to deal with. */
        record Abandoned(Plot plot) implements Outcome {}

        /** Nobody owns it, so there is nothing to give back. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** They are not the owner. */
        record NotTheOwner(Plot plot) implements Outcome {}
    }

    public Outcome run(UUID player, PlotId id) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(id, "id");

        var held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        if (!plot.isOwner(player)) {
            return new Outcome.NotTheOwner(plot);
        }
        plots.delete(id);
        return new Outcome.Abandoned(plot);
    }
}
