package com.uxplima.plots.application;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.personality.Kind;
import com.uxplima.plots.domain.personality.Personality;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Choosing what a plot sounds and looks like to stand in.
 *
 * <p>One use case for all four, because all four are the same four steps: find the plot, ask whether this
 * player may change its settings, ask whether the thing they named is on offer to them, write it. Four
 * classes would be four copies of the ownership check and the offer check, and the copy that drifts is the
 * one nobody reads.
 *
 * <p>Whether an entry exists and whether this player may use it is asked through one seam, because both
 * halves of that question live outside the domain: one is a file and the other is a permission node.
 */
@NullMarked
public final class SetPersonality {

    /**
     * Whether a player may use one entry of one kind.
     *
     * <p>Answers false for an entry the catalogue does not hold, so a name the operator took off the list
     * and a name the player has not unlocked are one answer here. They are different sentences to read and
     * the caller tells them apart; they are the same decision.
     */
    @FunctionalInterface
    public interface OnOffer {
        boolean to(UUID player, Kind kind, String id);
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** The plot feels different now. */
        record Changed(Plot plot, Kind kind) implements Outcome {}

        /** It already felt like that, so nothing was written. */
        record Unchanged(Plot plot, Kind kind) implements Outcome {}

        /** Nobody owns this plot. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** The player asking may not change the plot's settings. */
        record NotAllowed(Plot plot) implements Outcome {}

        /** The operator does not offer that, or does not offer it to them. */
        record NotOnOffer(Kind kind, String named) implements Outcome {}
    }

    private final PlotRepository plots;
    private final OnOffer offered;

    public SetPersonality(PlotRepository plots, OnOffer offered) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.offered = Objects.requireNonNull(offered, "offered");
    }

    /**
     * Choose one thing, or take it off.
     *
     * @param chosen the entry's id, or null to go back to whatever the server is doing
     */
    public Outcome set(UUID actor, PlotId id, Kind kind, @Nullable String chosen) {
        // Under the plot's lock, so two changes to one plot in the same moment cannot both read it
        // before either writes and the second write the first one away.
        return plots.locked(Objects.requireNonNull(id, "id"), () -> setHeld(actor, id, kind, chosen));
    }

    private Outcome setHeld(UUID actor, PlotId id, Kind kind, @Nullable String chosen) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");

        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        if (!plot.may(actor, TrustGrade.SETTINGS)) {
            return new Outcome.NotAllowed(plot);
        }
        // Taking a choice off is never refused. An entry the operator has stopped offering is still
        // written on the plots that chose it, and an owner who cannot take it off would be stuck with it.
        if (chosen != null && !offered.to(actor, kind, chosen)) {
            return new Outcome.NotOnOffer(kind, chosen);
        }
        Personality changed = plot.personality().with(kind, chosen);
        if (changed.equals(plot.personality())) {
            return new Outcome.Unchanged(plot, kind);
        }
        Plot saved = plot.withPersonality(changed);
        plots.save(saved);
        return new Outcome.Changed(saved, kind);
    }

    /** The seam, spelled out for a caller that wants to build one from a catalogue and the server. */
    public static OnOffer offeredWhen(
            BiPredicate<UUID, String> mayUse, java.util.function.BiPredicate<Kind, String> exists) {
        Objects.requireNonNull(mayUse, "mayUse");
        Objects.requireNonNull(exists, "exists");
        return (player, kind, id) -> exists.test(kind, id) && mayUse.test(player, id);
    }
}
