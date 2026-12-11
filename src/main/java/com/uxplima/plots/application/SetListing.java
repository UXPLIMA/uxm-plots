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

/**
 * Changing how a plot presents itself: the gate, the gallery, and the words it wears.
 *
 * <p>One use case rather than four, because all four are the same three steps: find the plot, ask whether
 * this player may change its settings, hand back a plot with one thing different. Four classes would be
 * four copies of the ownership check, and the copy that drifts is the one nobody reads.
 *
 * <p>Whether a tag exists and whether this player may use it is not asked here. That is the catalogue's
 * question and the server's, and the domain would have to know what a permission node is to ask it.
 */
@NullMarked
public final class SetListing {

    private final PlotRepository plots;

    public SetListing(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** The plot presents itself differently now. */
        record Changed(Plot plot) implements Outcome {}

        /** Nothing was different, so nothing was written. */
        record Unchanged(Plot plot) implements Outcome {}

        /** Nobody owns this plot. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** The player asking may not change the plot's settings. */
        record NotAllowed(Plot plot) implements Outcome {}

        /** The plot already wears as many tags as it may. */
        record TooManyTags(Plot plot, int limit) implements Outcome {}
    }

    /** Who may arrive. */
    public Outcome policy(UUID actor, PlotId id, VisitPolicy policy) {
        Objects.requireNonNull(policy, "policy");
        return change(actor, id, listing -> listing.withPolicy(policy));
    }

    /** Whether the gallery shows it. */
    public Outcome hidden(UUID actor, PlotId id, boolean hidden) {
        return change(actor, id, listing -> listing.withHidden(hidden));
    }

    /**
     * Put a tag on, or take it off when the plot is already wearing it.
     *
     * <p>One verb for both. A player typing the tag again means they have changed their mind about it, and
     * making them remember whether the verb is add or remove is a second thing to get wrong for no gain.
     */
    public Outcome toggleTag(UUID actor, PlotId id, PlotTag tag, int limit) {
        // Under the plot's lock, so two changes to one plot in the same moment cannot both read it
        // before either writes and the second write the first one away.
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
        // Under the plot's lock, so two changes to one plot in the same moment cannot both read it
        // before either writes and the second write the first one away.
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
            // Nothing moved, so nothing is written. A save here would be five statements and a row rewrite
            // to store what is already stored, on a command a player holds down to read the state.
            return new Outcome.Unchanged(plot);
        }
        Plot saved = plot.withListing(changed);
        plots.save(saved);
        return new Outcome.Changed(saved);
    }
}
