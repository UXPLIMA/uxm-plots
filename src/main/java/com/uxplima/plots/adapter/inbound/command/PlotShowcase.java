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

    public void pin(Player staff) {
        Objects.requireNonNull(staff, "staff");
        standingIn(staff)
                .ifPresent(plot ->
                        said(staff, featuring.put(plot, Showcase.PINNED, staff.getUniqueId()), Keys.PLOT_PINNED, plot));
    }

    public void unpin(Player staff) {
        Objects.requireNonNull(staff, "staff");
        standingIn(staff).ifPresent(plot -> {
            featuring.take(plot, Showcase.PINNED);
            messages.send(staff, Keys.PLOT_UNPINNED, Text.placeholder("plot", plot.toString()));
        });
    }

    private Optional<PlotId> standingIn(Player who) {
        org.bukkit.@org.jspecify.annotations.Nullable Location standing = who.getLocation();
        if (standing == null) {
            return Optional.empty();
        }
        Optional<PlotId> plot = where.plotAt(standing);
        if (plot.isEmpty()) {
            messages.send(who, Keys.PLOT_NOT_IN_A_PLOT);
        }
        return plot;
    }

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

    private static long hoursOf(Instant until) {
        Duration left = Duration.between(Instant.now(), until);
        return left.toDays() > 365L ? 0L : Math.max(0L, (left.toSeconds() + 3599L) / 3600L);
    }
}
