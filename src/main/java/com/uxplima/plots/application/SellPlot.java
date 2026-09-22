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

/**
 * Putting a plot up for sale, taking the sign down, and handing one over.
 *
 * <p><b>A sale moves the plot. It does not copy it and it does not clean it.</b> The build stays, the
 * members stay, the bans stay, the settings stay, and everything keyed to the plot stays with it: the
 * ratings people gave it, the visits it has had, the guestbook, the tips, the contest places it took.
 * A buyer who paid for a well known build and got an empty square with no history has not bought what
 * they were shown, and none of it can be put back.
 *
 * <p>That is why this is not an abandon followed by a claim. An abandon forgets a plot's ratings and its
 * visits and its book on purpose, because a plot going back on the market should not carry what the last
 * owner earned; a sale is the opposite thing wearing a similar shape.
 *
 * <p>Nothing here moves money. The caller takes the price and hands back whether it went through, which is
 * the same order a claim, a tip and a shop purchase already use: the money moves first, and only then is
 * anything written.
 */
@NullMarked
public final class SellPlot {

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** The sign is up. */
        record Listed(ForSale sale) implements Outcome {}

        /** The sign is down. */
        record Unlisted(PlotId plot) implements Outcome {}

        /** It changed hands, and this is what it cost. */
        record Sold(Plot plot, UUID seller, Money price) implements Outcome {}

        /** Nobody owns this plot. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** The player asking does not own it, and only an owner sells. */
        record NotTheOwner(Plot plot) implements Outcome {}

        /** There is no sign on it. */
        record NotForSale(PlotId id) implements Outcome {}

        /** They are looking at their own sign. */
        record TheirOwn(PlotId id) implements Outcome {}

        /** They hold as many plots as they may. */
        record AtTheirLimit(int limit) implements Outcome {}

        /** They could not pay. Nothing moved. */
        record CannotAfford(Money price) implements Outcome {}
    }

    private final PlotRepository plots;
    private final SaleRepository sales;
    private final PlotLimits limits;
    private final Clock clock;

    /**
     * Told to break up whatever group holds the plot, before it changes hands.
     *
     * <p>The same seam a plot given back uses, for the same reason. A merge answers every question about a
     * member with its root's plot, so a plot sold out of a group was answered by the seller's root: the
     * buyer stood on land they had paid for and read the seller's name, flags and trust list on it.
     */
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

    /**
     * Put a plot up, or change what it is up for.
     *
     * <p>Only the owner, and not a trusted member with settings. Somebody allowed to change a plot's flags
     * is not somebody allowed to sell it out from under the person who owns it.
     */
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

    /** Take the sign down. */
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

    /** Every plot on the market whose sign is still the owner's, newest first. */
    public java.util.List<ForSale> onTheMarket() {
        return sales.all().stream()
                .filter(sale -> plots.find(sale.plot())
                        .map(plot -> sale.stillSoldBy(plot.owner()))
                        .orElse(false))
                .toList();
    }

    /** What a plot is up for, when it is up for anything and the sign is still the owner's. */
    public Optional<ForSale> priceOf(PlotId id) {
        Objects.requireNonNull(id, "id");
        return sales.of(id)
                .filter(sale -> plots.find(id)
                        .map(plot -> sale.stillSoldBy(plot.owner()))
                        .orElse(false));
    }

    /**
     * Hand a plot over.
     *
     * <p>Every refusal happens before {@code pay} is called, so a buyer who is told no has had nothing
     * taken. The plot is written after the money moves and the sign comes down last, which is the order
     * that cannot leave a plot sold twice: the sign is what a second buyer would find.
     */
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
        // Everything the plot was, under a new name. Nothing is forgotten and nothing is reset: the
        // ratings, the visits, the book, the tips and the contest places are all keyed to the plot, and
        // they stay because nothing here goes near them.
        // Out of its group first, then read again: until it leaves, the plot this was asked about answers as
        // its group's root, and the root is not what was for sale.
        unmerge.accept(plot.owner(), id);
        plot = plots.find(id).orElse(plot);
        Plot sold = plot.ownedBy(buyer, clock.instant());
        plots.save(sold);
        sales.remove(id);
        return new Outcome.Sold(sold, sale.get().seller(), price);
    }
}
