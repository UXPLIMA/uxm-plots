package com.uxplima.plots.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.RentRepository;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForRent;
import com.uxplima.plots.domain.sale.Tenancy;
import org.jspecify.annotations.NullMarked;

/**
 * Letting a plot for a while, and asking whether somebody's while is up.
 *
 * <p><b>Nothing here destroys anything, and nothing here ever will.</b> A rent that runs out takes away a
 * right to build and leaves everything else exactly as it was: the blocks, the plot, the owner, the
 * tenant's row. There is nothing to undo because nothing was moved, and that is the whole reason renting is
 * safe to offer at all. Every competitor that resets a plot when rent lapses is one apology away from
 * somebody's month of work.
 *
 * <p><b>Whether a tenancy has run out is worked out from the clock.</b> There is no lapsed flag and no
 * sweep that sets one. A stored state is wrong every time the server is down over the moment it should
 * have changed, and a sweep that set it is a sweep somebody eventually asks to also tidy the plot up.
 *
 * <p>Nothing here moves money either. The caller takes the rent and hands back whether it went through,
 * the same order everything else in this plugin uses.
 */
@NullMarked
public final class RentPlot {

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** The sign is up. */
        record Offered(ForRent offer) implements Outcome {}

        /** The sign is down. */
        record Withdrawn(PlotId plot) implements Outcome {}

        /** They are renting it, until this moment. */
        record Renting(Tenancy tenancy, Money price, boolean renewed) implements Outcome {}

        /** Nobody owns this plot. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** The player asking does not own it, and only an owner lets. */
        record NotTheOwner(Plot plot) implements Outcome {}

        /** There is no sign on it. */
        record NotForRent(PlotId id) implements Outcome {}

        /** They own it, so there is nothing to rent. */
        record TheirOwn(PlotId id) implements Outcome {}

        /** Somebody else's time on it has not run out yet. */
        record AlreadyLet(Tenancy tenancy) implements Outcome {}

        /** They could not pay. Nothing moved. */
        record CannotAfford(Money price) implements Outcome {}
    }

    private final PlotRepository plots;
    private final RentRepository rents;
    private final Clock clock;

    public RentPlot(PlotRepository plots, RentRepository rents, Clock clock) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.rents = Objects.requireNonNull(rents, "rents");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Put a plot up to let, or change the terms. */
    public Outcome offer(UUID owner, PlotId id, Money price, Duration period) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(id, "id");
        // The build, whichever square it was asked from: a merged build is let whole or not at all.
        PlotId build = buildOf(id);
        Objects.requireNonNull(price, "price");
        Objects.requireNonNull(period, "period");

        Optional<Plot> held = plots.find(build);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(build);
        }
        if (!held.get().isOwner(owner)) {
            return new Outcome.NotTheOwner(held.get());
        }
        ForRent offer = new ForRent(build, owner, price, period, clock.instant());
        rents.saveOffer(offer);
        return new Outcome.Offered(offer);
    }

    /** The build a square belongs to: its merge's root, or the square itself. */
    private PlotId buildOf(PlotId square) {
        return plots.find(square).map(Plot::id).orElse(square);
    }

    /** Take the sign down. A tenancy already running is untouched: it was paid for. */
    public Outcome withdraw(UUID owner, PlotId id) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(id, "id");
        PlotId build = buildOf(id);

        Optional<Plot> held = plots.find(build);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(build);
        }
        if (!held.get().isOwner(owner)) {
            return new Outcome.NotTheOwner(held.get());
        }
        if (rents.offerOn(build).isEmpty()) {
            return new Outcome.NotForRent(build);
        }
        rents.removeOffer(build);
        return new Outcome.Withdrawn(build);
    }

    /** What a plot is offered at, when the sign is still the owner's. */
    public Optional<ForRent> termsOf(PlotId id) {
        Objects.requireNonNull(id, "id");
        PlotId build = buildOf(id);
        return rents.offerOn(build)
                .filter(offer -> plots.find(build)
                        .map(plot -> offer.stillLetBy(plot.owner()))
                        .orElse(false));
    }

    /** Every plot on offer whose sign is still its owner's and that nobody is renting now, newest first. */
    public List<ForRent> onOffer() {
        Instant now = clock.instant();
        // A plot let right now is not on offer: a second tenant would only be told it is taken.
        return rents.allOffers().stream()
                .filter(offer -> plots.find(offer.plot())
                        .map(plot -> offer.stillLetBy(plot.owner()))
                        .orElse(false))
                .filter(offer -> rents.tenancyOn(offer.plot())
                        .filter(tenancy -> stands(tenancy, now))
                        .isEmpty())
                .toList();
    }

    /**
     * Whether somebody is renting this plot right now.
     *
     * <p>The one question the protection layer asks. It reads a row and a clock and nothing else, so it is
     * safe on the thread a block event arrives on.
     */
    public boolean isRentedBy(UUID player, PlotId id) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(id, "id");
        PlotId build = buildOf(id);
        return rents.tenancyOn(build)
                .filter(tenancy -> tenancy.tenant().equals(player))
                .map(tenancy -> stands(tenancy, clock.instant()))
                .orElse(false);
    }

    /**
     * Whether a tenancy still holds: its period has not run out, and the plot is still its landlord's.
     *
     * <p>A tenancy is the landlord's to give. Only the clock was read, so a plot sold, or given back and
     * claimed by somebody else, still had its old tenant building on it: on a build the new owner never let
     * to anybody, for a price paid to somebody else. And the old row said the plot was let, so the new
     * owner's own terms could let it to nobody until the old period ran out.
     */
    private boolean stands(Tenancy tenancy, Instant now) {
        return tenancy.runsAt(now)
                && plots.find(tenancy.plot())
                        .map(plot -> plot.isOwner(tenancy.owner()))
                        .orElse(false);
    }

    /** Who is renting a plot right now, when anybody is. */
    public Optional<Tenancy> runningOn(PlotId id) {
        Objects.requireNonNull(id, "id");
        PlotId build = buildOf(id);
        return rents.tenancyOn(build).filter(tenancy -> stands(tenancy, clock.instant()));
    }

    /** What one player is renting right now, which is what a list command draws. */
    public List<Tenancy> running(UUID tenant) {
        Objects.requireNonNull(tenant, "tenant");
        Instant now = clock.instant();
        return rents.tenanciesOf(tenant).stream()
                .filter(tenancy -> stands(tenancy, now))
                .toList();
    }

    /**
     * Take a plot for a period, or take another period on one already held.
     *
     * <p>Every refusal happens before {@code pay} is called, so a tenant told no has had nothing taken.
     * A tenancy that has run out is renewed rather than replaced, so the row keeps the day they first
     * moved in.
     */
    public Outcome rent(UUID tenant, PlotId id, Predicate<Money> pay) {
        Objects.requireNonNull(tenant, "tenant");
        Objects.requireNonNull(id, "id");
        PlotId build = buildOf(id);
        Objects.requireNonNull(pay, "pay");

        Optional<Plot> held = plots.find(build);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(build);
        }
        if (held.get().isOwner(tenant)) {
            return new Outcome.TheirOwn(build);
        }
        Optional<ForRent> offer = termsOf(build);
        if (offer.isEmpty()) {
            return new Outcome.NotForRent(build);
        }
        Instant now = clock.instant();
        // A row the previous owner let is not this owner's, so it neither blocks a new tenant nor renews.
        Optional<Tenancy> standing = rents.tenancyOn(build)
                .filter(tenancy -> tenancy.owner().equals(held.get().owner()));
        if (standing.isPresent()
                && standing.get().runsAt(now)
                && !standing.get().tenant().equals(tenant)) {
            return new Outcome.AlreadyLet(standing.get());
        }
        Money price = offer.get().price();
        if (!pay.test(price)) {
            return new Outcome.CannotAfford(price);
        }
        boolean renewed = standing.isPresent() && standing.get().tenant().equals(tenant);
        Tenancy taken = renewed
                ? standing.get().extendedBy(offer.get().period(), now)
                : Tenancy.starting(
                        build, tenant, held.get().owner(), now, offer.get().period());
        rents.saveTenancy(taken);
        return new Outcome.Renting(taken, price, renewed);
    }
}
