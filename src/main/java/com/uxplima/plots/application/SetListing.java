package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;
import java.util.function.UnaryOperator;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotListing;
import com.uxplima.plots.domain.PlotTag;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.VisitPolicy;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class SetListing {

    private final PlotRepository plots;

    public SetListing(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    @NullMarked
    public sealed interface Outcome {

        record Changed(Plot plot) implements Outcome {}

        record Unchanged(Plot plot) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotAllowed(Plot plot) implements Outcome {}

        record TooManyTags(Plot plot, int limit) implements Outcome {}
    }

    public Outcome policy(UUID actor, PlotId id, VisitPolicy policy) {
        Objects.requireNonNull(policy, "policy");
        return change(actor, id, listing -> listing.withPolicy(policy));
    }

    public Outcome hidden(UUID actor, PlotId id, boolean hidden) {
        return change(actor, id, listing -> listing.withHidden(hidden));
    }

    public Outcome toggleTag(UUID actor, PlotId id, PlotTag tag, int limit) {
        return plots.locked(Objects.requireNonNull(id, "id"), () -> toggleTagHeld(actor, id, tag, limit));
    }

    private Outcome toggleTagHeld(UUID actor, PlotId id, PlotTag tag, int limit) {
        Objects.requireNonNull(tag, "tag");
        var held = plots.find(id);
        if (held.isPresent()
                && held.get().may(actor, TrustGrade.SETTINGS)
                && !held.get().listing().wears(tag)
                && held.get().listing().tags().size() >= limit) {
            return new Outcome.TooManyTags(held.get(), limit);
        }
        return change(actor, id, listing -> listing.wears(tag) ? listing.withoutTag(tag) : listing.withTag(tag));
    }

    private Outcome change(UUID actor, PlotId id, UnaryOperator<PlotListing> how) {
        return plots.locked(Objects.requireNonNull(id, "id"), () -> changeHeld(actor, id, how));
    }

    private Outcome changeHeld(UUID actor, PlotId id, UnaryOperator<PlotListing> how) {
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
        PlotListing changed = how.apply(plot.listing());
        if (changed.equals(plot.listing())) {
            return new Outcome.Unchanged(plot);
        }
        Plot saved = plot.withListing(changed);
        plots.save(saved);
        return new Outcome.Changed(saved);
    }
}
