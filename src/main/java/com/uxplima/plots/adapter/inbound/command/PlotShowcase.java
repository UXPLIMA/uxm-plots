package com.uxplima.plots.adapter.inbound.command;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.Payments;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.outbound.ReadableMoney;
import com.uxplima.plots.application.FeaturePlots;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.gallery.Showcase;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * Putting a build in one of the gallery's two rows.
 *
 * <p>Staff pin the build they are standing in; a player pays to put their own build in the other row, and
 * only their own.
 * Standing in it rather than naming it, because somebody deciding a build is worth showing is looking at
 * it, and asking them to spell a plot id is asking them to know something they can see.
 *
 * <p><b>Neither of these can move a build up the ranking, and nothing here can reach the ranking at all.</b>
 * The rows are drawn above it and read from their own store. A gallery that sells rank is a gallery nobody
 * trusts.
 *
 * <p>The money moves before the row is written, which is the order everything in this plugin that takes
 * money uses.
 */
@NullMarked
public final class PlotShowcase {

    private final FeaturePlots featuring;
    private final PlotLocations where;
    private final com.uxplima.plots.application.port.PlotRepository plots;
    private final Currencies currencies;
    private final Messages messages;
    private final Scheduler scheduler;
    private final java.util.function.Supplier<FeaturePlots.Rules> rules;
    private final Logger logger;

    public PlotShowcase(
            FeaturePlots featuring,
            PlotLocations where,
            com.uxplima.plots.application.port.PlotRepository plots,
            Currencies currencies,
            java.util.function.Supplier<FeaturePlots.Rules> rules,
            Messages messages,
            Scheduler scheduler,
            Logger logger) {
        this.featuring = Objects.requireNonNull(featuring, "featuring");
        this.where = Objects.requireNonNull(where, "where");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.currencies = Objects.requireNonNull(currencies, "currencies");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Staff put the build they are standing in on the pinned row. */
    public void pin(Player staff) {
        Objects.requireNonNull(staff, "staff");
        standingIn(staff)
                .ifPresent(plot ->
                        said(staff, featuring.put(plot, Showcase.PINNED, staff.getUniqueId()), Keys.PLOT_PINNED, plot));
    }

    /** Staff take it off the pinned row again. */
    public void unpin(Player staff) {
        Objects.requireNonNull(staff, "staff");
        standingIn(staff).ifPresent(plot -> {
            featuring.take(plot, Showcase.PINNED);
            messages.send(staff, Keys.PLOT_UNPINNED, Text.placeholder("plot", plot.toString()));
        });
    }

    /**
     * The plot somebody is standing in, or a line saying they are not in one.
     *
     * <p>Standing in it rather than naming it, because somebody deciding a build is worth showing is
     * looking at it, and asking them to spell a plot id is asking them to know something they can see.
     */
    private Optional<PlotId> standingIn(Player who) {
        org.bukkit.@org.jspecify.annotations.Nullable Location standing = who.getLocation();
        if (standing == null) {
            // An entity with no location is somebody who has already left. There is nobody to answer.
            return Optional.empty();
        }
        Optional<PlotId> plot = where.plotAt(standing);
        if (plot.isEmpty()) {
            messages.send(who, Keys.PLOT_NOT_IN_A_PLOT);
        }
        return plot;
    }

    /** What a place in the paid row costs and how many are left. */
    public void offer(Player asking) {
        Objects.requireNonNull(asking, "asking");
        Optional<Money> price = rules.get().forSale();
        if (price.isEmpty()) {
            messages.send(asking, Keys.PLOT_SPONSOR_NOT_FOR_SALE);
            return;
        }
        messages.send(
                asking,
                Keys.PLOT_SPONSOR_OFFER,
                Text.placeholder("price", ReadableMoney.of(price.get(), messages, asking)),
                Text.placeholder("free", String.valueOf(featuring.freeIn(Showcase.SPONSORED))),
                Text.placeholder(
                        "hours", String.valueOf(rules.get().sponsoredFor().toHours())));
    }

    /**
     * A player pays to put their build in the sponsored row.
     *
     * <p>The refusals come first, then the money, then the row. A row written before the money moved is a
     * place somebody did not pay for; money taken before the refusals is money taken for nothing.
     */
    public void sponsor(Player buyer) {
        Objects.requireNonNull(buyer, "buyer");
        PlotId plot = standingIn(buyer).orElse(null);
        if (plot == null) {
            return;
        }
        Optional<Money> price = rules.get().forSale();
        if (refusedBeforeTheCharge(buyer, plot, price)) {
            return;
        }
        Currency currency = currencies.find(price.get().currency()).orElse(null);
        if (currency == null || !currency.isReady()) {
            // A place is for sale. What is wrong is the server, and the operator selling the row is the
            // one person who can fix it and the last one to hear about it.
            messages.send(
                    buyer,
                    Keys.PLOT_SPONSOR_NOT_READY,
                    Text.placeholder("currency", ReadableMoney.name(price.get().currency(), messages, buyer)));
            logger.warn(
                    "event=sponsor_currency_missing currency={}",
                    price.get().currency().id());
            return;
        }
        Payments payments = new Payments(scheduler);
        payments.charge(buyer, currency, price.get(), paid -> {
            if (!Boolean.TRUE.equals(paid)) {
                messages.send(
                        buyer,
                        Keys.PLOT_SPONSOR_NOT_ENOUGH,
                        Text.placeholder("price", ReadableMoney.of(price.get(), messages, buyer)));
                return;
            }
            FeaturePlots.Outcome outcome = featuring.put(plot, Showcase.SPONSORED, buyer.getUniqueId());
            if (!(outcome instanceof FeaturePlots.Outcome.Showing)) {
                // The row filled up, or took this build, between the check and the money. The place is not theirs, so
                // the
                // money goes back: a shop that took the money and gave nothing is the complaint that gets
                // a plugin refunded. Back through the same seam it left by, because this callback is on
                // the async lane and a refund in diamonds is a write to the buyer's inventory.
                payments.pay(buyer, currency, price.get(), back -> {
                    if (!Boolean.TRUE.equals(back)) {
                        logger.warn(
                                "event=sponsor_refund_failed player={} amount={}", buyer.getUniqueId(), price.get());
                    }
                    said(buyer, outcome, Keys.PLOT_SPONSORED, plot);
                });
                return;
            }
            said(buyer, outcome, Keys.PLOT_SPONSORED, plot);
        });
    }

    /**
     * Every refusal that is known before the money moves, said and answered here.
     *
     * <p>The build is the buyer's own. A place bought for an unclaimed square draws nothing, because the
     * gallery has no card for it, and a place bought for somebody else's build puts it on show without its
     * owner asking. A build already in the row was charged for and refunded, and a refund is a second payment
     * that can fail, so that one is asked here as well.
     */
    private boolean refusedBeforeTheCharge(Player buyer, PlotId plot, Optional<Money> price) {
        Optional<com.uxplima.plots.domain.Plot> held = plots.find(plot);
        if (held.isEmpty()) {
            messages.send(buyer, Keys.PLOT_NOT_CLAIMED);
            return true;
        }
        if (!held.get().isOwner(buyer.getUniqueId())) {
            messages.send(buyer, Keys.PLOT_OWNER_ONLY);
            return true;
        }
        if (price.isEmpty()) {
            messages.send(buyer, Keys.PLOT_SPONSOR_NOT_FOR_SALE);
            return true;
        }
        if (featuring.showingUntil(plot, Showcase.SPONSORED).isPresent()) {
            messages.send(buyer, Keys.PLOT_SHOWCASE_ALREADY, Text.placeholder("plot", plot.toString()));
            return true;
        }
        if (featuring.freeIn(Showcase.SPONSORED) <= 0) {
            messages.send(
                    buyer,
                    Keys.PLOT_SPONSOR_ROW_FULL,
                    Text.placeholder("slots", String.valueOf(rules.get().sponsoredSlots())));
            return true;
        }
        return false;
    }

    /** What came of it, in the words of whichever row it was. */
    private void said(Player who, FeaturePlots.Outcome outcome, Keys done, PlotId plot) {
        switch (outcome) {
            case FeaturePlots.Outcome.Showing showing ->
                messages.send(
                        who,
                        done,
                        Text.placeholder("plot", plot.toString()),
                        Text.placeholder("hours", String.valueOf(hoursOf(showing.until()))));
            case FeaturePlots.Outcome.AlreadyThere already ->
                messages.send(who, Keys.PLOT_SHOWCASE_ALREADY, Text.placeholder("plot", plot.toString()));
            case FeaturePlots.Outcome.RowIsFull full ->
                messages.send(who, Keys.PLOT_SHOWCASE_FULL, Text.placeholder("slots", String.valueOf(full.slots())));
            case FeaturePlots.Outcome.RowIsOff off -> messages.send(who, Keys.PLOT_SHOWCASE_OFF);
        }
    }

    /**
     * How long a place lasts, said in hours and rounded up, with a pinned one reading as none rather than as a
     * century. Up, because the place was bought a moment ago: a week reads 168 hours, not 167.
     */
    private static long hoursOf(Instant until) {
        Duration left = Duration.between(Instant.now(), until);
        return left.toDays() > 365L ? 0L : Math.max(0L, (left.toSeconds() + 3599L) / 3600L);
    }
}
