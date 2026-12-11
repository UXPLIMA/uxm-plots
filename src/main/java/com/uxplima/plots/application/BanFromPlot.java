package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Keeping somebody off your plot.
 *
 * <p>A ban is stronger than taking a grade away: it beats every grade they hold, it takes them off the
 * member list, and it stops them teleporting in. That is what an owner means when they ban somebody, and a
 * product that only stopped them building would be a product whose ban does not work.
 *
 * <p>Only the owner may do it. A member with settings may hand out grades, but deciding who is not welcome
 * is a different thing from deciding who may build, and an owner who came back to find their friend banned
 * by another member would be right to be angry.
 */
@NullMarked
public final class BanFromPlot {

    private final PlotRepository plots;

    /**
     * Whether this player is somebody an owner may not shut out.
     *
     * <p>Requirement twelve, second half. The first half already held: the access layer asks for the
     * bypass node before it asks about a ban, so a member of staff was never actually kept out. <b>What
     * was missing is that the ban went through anyway.</b> The owner was told it worked, and it had not;
     * the plot's banned list carried a moderator's name, which that moderator can read; and an owner who
     * did not want to be moderated could put every one of them on it.
     *
     * <p>A seam rather than the server, because this is the application layer and permissions belong to
     * the platform. <b>It answers no for a player who is not online</b>, which is the honest limit: an
     * absent player holds nothing this plugin can read. A ban written while they are away is still a ban
     * that does nothing when they come back, because the access layer asks the node and not the list.
     */
    private final Predicate<UUID> cannotBeShutOut;

    /**
     * Told to put a newly banned player out of the plot, if they are standing in it.
     *
     * <p>Requirement twelve: a ban keeps a player out. The entrance refuses a banned player on the way in,
     * and walking about inside is not coming in, so somebody banned while they stood in the build stayed in
     * it, watching, for as long as they liked. A seam, because where somebody stands and how they are moved
     * are the server's.
     */
    private final java.util.function.BiConsumer<UUID, PlotId> putOut;

    public BanFromPlot(
            PlotRepository plots, Predicate<UUID> cannotBeShutOut, java.util.function.BiConsumer<UUID, PlotId> putOut) {
        this.putOut = Objects.requireNonNull(putOut, "putOut");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.cannotBeShutOut = Objects.requireNonNull(cannotBeShutOut, "cannotBeShutOut");
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** They are out. */
        record Banned(Plot plot, UUID player) implements Outcome {}

        /** Nobody owns this plot. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** Only the owner decides who is not welcome. */
        record NotTheOwner(Plot plot) implements Outcome {}

        /** The owner cannot ban themselves. */
        record TheOwner(Plot plot) implements Outcome {}

        /** They were already banned. */
        record AlreadyBanned(Plot plot, UUID player) implements Outcome {}

        /** They hold the node that reads every plot, so a ban on them would say something untrue. */
        record TheyAreStaff(Plot plot, UUID player) implements Outcome {}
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
        if (plot.isOwner(player)) {
            return new Outcome.TheOwner(plot);
        }
        if (cannotBeShutOut.test(player)) {
            return new Outcome.TheyAreStaff(plot, player);
        }
        if (plot.isBanned(player)) {
            return new Outcome.AlreadyBanned(plot, player);
        }
        Plot changed = plot.withBan(player);
        plots.save(changed);
        putOut.accept(player, changed.id());
        return new Outcome.Banned(changed, player);
    }
}
