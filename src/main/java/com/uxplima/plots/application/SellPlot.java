package com.uxplima.plots.application;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

import com.uxplima.plots.application.port.PlotLimits;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.SaleRepository;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForSale;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class SellPlot {

    @NullMarked
    public sealed interface Outcome {

        record Listed(ForSale sale) implements Outcome {}

        record Unlisted(PlotId plot) implements Outcome {}

        record Sold(Plot plot, UUID seller, Money price) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotTheOwner(Plot plot) implements Outcome {}

        record NotForSale(PlotId id) implements Outcome {}

        record TheirOwn(PlotId id) implements Outcome {}

        record AtTheirLimit(int limit) implements Outcome {}

        record CannotAfford(Money price) implements Outcome {}
    }

    private final PlotRepository plots;
    private final SaleRepository sales;
    private final PlotLimits limits;
    private final Clock clock;

    private final java.util.function.BiConsumer<UUID, PlotId> unmerge;

    public SellPlot(
            PlotRepository plots,
            SaleRepository sales,
            PlotLimits limits,
            Clock clock,
            java.util.function.BiConsumer<UUID, PlotId> unmerge) {
        this.unmerge = Objects.requireNonNull(unmerge, "unmerge");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.sales = Objects.requireNonNull(sales, "sales");
        this.limits = Objects.requireNonNull(limits, "limits");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Outcome list(UUID seller, PlotId id, Money price) {
        Objects.requireNonNull(seller, "seller");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(price, "price");

        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        if (!held.get().isOwner(seller)) {
            return new Outcome.NotTheOwner(held.get());
        }
        ForSale sale = new ForSale(id, seller, price, clock.instant());
        sales.save(sale);
        return new Outcome.Listed(sale);
    }

    public Outcome unlist(UUID seller, PlotId id) {
        Objects.requireNonNull(seller, "seller");
        Objects.requireNonNull(id, "id");

        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        if (!held.get().isOwner(seller)) {
            return new Outcome.NotTheOwner(held.get());
        }
        if (sales.of(id).isEmpty()) {
            return new Outcome.NotForSale(id);
        }
        sales.remove(id);
        return new Outcome.Unlisted(id);
    }

    public java.util.List<ForSale> onTheMarket() {
        return sales.all().stream()
                .filter(sale -> plots.find(sale.plot())
                        .map(plot -> sale.stillSoldBy(plot.owner()))
                        .orElse(false))
                .toList();
    }

    public Optional<ForSale> priceOf(PlotId id) {
        Objects.requireNonNull(id, "id");
        return sales.of(id)
                .filter(sale -> plots.find(id)
                        .map(plot -> sale.stillSoldBy(plot.owner()))
                        .orElse(false));
    }

    public Outcome buy(UUID buyer, PlotId id, Predicate<Money> pay) {
        Objects.requireNonNull(buyer, "buyer");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(pay, "pay");

        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        Optional<ForSale> sale = priceOf(id);
        if (sale.isEmpty()) {
            return new Outcome.NotForSale(id);
        }
        if (plot.isOwner(buyer)) {
            return new Outcome.TheirOwn(id);
        }
        int limit = limits.everywhere(buyer);
        if (limit > 0 && plots.ownedBy(buyer).size() >= limit) {
            return new Outcome.AtTheirLimit(limit);
        }
        Money price = sale.get().price();
        if (!pay.test(price)) {
            return new Outcome.CannotAfford(price);
        }
        unmerge.accept(plot.owner(), id);
        plot = plots.find(id).orElse(plot);
        Plot sold = plot.ownedBy(buyer, clock.instant());
        plots.save(sold);
        sales.remove(id);
        return new Outcome.Sold(sold, sale.get().seller(), price);
    }
}
