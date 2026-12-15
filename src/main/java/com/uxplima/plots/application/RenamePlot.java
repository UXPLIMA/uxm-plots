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

@NullMarked
public final class RenamePlot {

    private final PlotRepository plots;

    public RenamePlot(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    @NullMarked
    public sealed interface Outcome {

        record Renamed(Plot plot, boolean firstName) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotAllowed(Plot plot) implements Outcome {}
    }

    public Outcome run(UUID actor, PlotId id, @Nullable PlotName name) {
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
