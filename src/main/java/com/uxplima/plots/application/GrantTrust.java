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
 * Letting somebody onto your plot, one grade at a time.
 *
 * <p>The grant replaces whatever they held rather than adding to it, which is what makes taking one grade
 * away the same verb as giving one. Two verbs where one would do is two chances to get it wrong, and the
 * one that gets it wrong here hands somebody the owner's chests.
 *
 * <p>Only the owner and a member holding {@link TrustGrade#SETTINGS} may do it, and neither of them may
 * grant {@code SETTINGS} itself: a member who could hand out their own grade could hand it to somebody the
 * owner has never met, and the owner would find out by losing the plot's settings.
 */
@NullMarked
public final class GrantTrust {

    private final PlotRepository plots;

    public GrantTrust(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** They hold exactly these grades now. */
        record Granted(Plot plot, UUID player, Set<TrustGrade> grades) implements Outcome {}

        /** Nobody owns this plot, so there is nothing to be trusted on. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** The player asking may not change the member list. */
        record NotAllowed(Plot plot) implements Outcome {}

        /** They are the owner, and the owner is not a member of their own plot. */
        record TheOwner(Plot plot) implements Outcome {}

        /** Only the owner may hand out the grade that hands out grades. */
        record OwnerOnlyGrade(Plot plot, TrustGrade grade) implements Outcome {}

        /** They are banned from this plot, so trusting them would say two things at once. */
        record Banned(Plot plot, UUID player) implements Outcome {}
    }

    /** Give {@code player} exactly {@code grades} on {@code id}, at {@code actor}'s request. */
    public Outcome run(UUID actor, PlotId id, UUID player, Set<TrustGrade> grades) {
        // Under the plot's lock, so two changes to one plot in the same moment cannot both read it
        // before either writes and the second write the first one away.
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
