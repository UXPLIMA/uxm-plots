package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.TrustGrade;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Writing a name on a plot, and taking it off again.
 *
 * <p>The name is what the gallery searches and what a visitor reads on the hologram, so it is a setting
 * rather than a possession: a member the owner trusted with settings may change it. The id underneath it
 * never changes, so nothing that was written down about this plot is lost when it is renamed.
 */
@NullMarked
public final class RenamePlot {

    private final PlotRepository plots;

    public RenamePlot(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /**
         * It is called that now, or called nothing when the name was taken off.
         *
         * @param firstName whether it had no name before and has one now, which is a builder saying the
         *     build is finished: requirement forty five tells their followers
         */
        record Renamed(Plot plot, boolean firstName) implements Outcome {}

        /** Nobody owns this plot. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** The player asking may not change the plot's settings. */
        record NotAllowed(Plot plot) implements Outcome {}
    }

    /** Call {@code id} {@code name}, or take its name off when {@code name} is null. */
    public Outcome run(UUID actor, PlotId id, @Nullable PlotName name) {
        // Under the plot's lock, so two changes to one plot in the same moment cannot both read it
        // before either writes and the second write the first one away.
        return plots.locked(Objects.requireNonNull(id, "id"), () -> runHeld(actor, id, name));
    }

    private Outcome runHeld(UUID actor, PlotId id, @Nullable PlotName name) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(id, "id");

        var held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        if (!plot.may(actor, TrustGrade.SETTINGS)) {
            return new Outcome.NotAllowed(plot);
        }
        Plot changed = plot.renamedTo(name);
        plots.save(changed);
        return new Outcome.Renamed(
                changed, plot.displayName().isEmpty() && changed.displayName().isPresent());
    }
}
