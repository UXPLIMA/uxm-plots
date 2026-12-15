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

@NullMarked
public final class RentPlot {

    @NullMarked
    public sealed interface Outcome {

        record Offered(ForRent offer) implements Outcome {}

        record Withdrawn(PlotId plot) implements Outcome {}

        record Renting(Tenancy tenancy, Money price, boolean renewed) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotTheOwner(Plot plot) implements Outcome {}

        record NotForRent(PlotId id) implements Outcome {}

        record TheirOwn(PlotId id) implements Outcome {}

        record AlreadyLet(Tenancy tenancy) implements Outcome {}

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

    public Outcome offer(UUID owner, PlotId id, Money price, Duration period) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(id, "id");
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

    private PlotId buildOf(PlotId square) {
        return plots.find(square).map(Plot::id).orElse(square);
    }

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

    public Optional<ForRent> termsOf(PlotId id) {
        Objects.requireNonNull(id, "id");
        PlotId build = buildOf(id);
        return rents.offerOn(build)
                .filter(offer -> plots.find(build)
                        .map(plot -> offer.stillLetBy(plot.owner()))
                        .orElse(false));
    }

    public List<ForRent> onOffer() {
        Instant now = clock.instant();
        return rents.allOffers().stream()
                .filter(offer -> plots.find(offer.plot())
                        .map(plot -> offer.stillLetBy(plot.owner()))
                        .orElse(false))
                .filter(offer -> rents.tenancyOn(offer.plot())
                        .filter(tenancy -> stands(tenancy, now))
                        .isEmpty())
                .toList();
    }

    public boolean isRentedBy(UUID player, PlotId id) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(id, "id");
        PlotId build = buildOf(id);
        return rents.tenancyOn(build)
                .filter(tenancy -> tenancy.tenant().equals(player))
                .map(tenancy -> stands(tenancy, clock.instant()))
                .orElse(false);
    }

    private boolean stands(Tenancy tenancy, Instant now) {
        return tenancy.runsAt(now)
                && plots.find(tenancy.plot())
                        .map(plot -> plot.isOwner(tenancy.owner()))
                        .orElse(false);
    }

    public Optional<Tenancy> runningOn(PlotId id) {
        Objects.requireNonNull(id, "id");
        PlotId build = buildOf(id);
        return rents.tenancyOn(build).filter(tenancy -> stands(tenancy, clock.instant()));
    }

    public List<Tenancy> running(UUID tenant) {
        Objects.requireNonNull(tenant, "tenant");
        Instant now = clock.instant();
        return rents.tenanciesOf(tenant).stream()
                .filter(tenancy -> stands(tenancy, now))
                .toList();
    }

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
