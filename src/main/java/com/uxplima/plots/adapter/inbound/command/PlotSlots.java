package com.uxplima.plots.adapter.inbound.command;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.Payments;
import com.uxplima.plots.adapter.outbound.ReadableMoney;
import com.uxplima.plots.application.BuyASlot;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.PlotLimits;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

@NullMarked
public final class PlotSlots {

    private final BuyASlot buying;
    private final PlotRepository plots;
    private final PlotLimits limits;
    private final Currencies currencies;
    private final Messages messages;
    private final Scheduler scheduler;
    private final Logger logger;

    public PlotSlots(
            BuyASlot buying,
            PlotRepository plots,
            PlotLimits limits,
            Currencies currencies,
            Messages messages,
            Scheduler scheduler,
            Logger logger) {
        this.buying = Objects.requireNonNull(buying, "buying");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.limits = Objects.requireNonNull(limits, "limits");
        this.currencies = Objects.requireNonNull(currencies, "currencies");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void show(Player asking) {
        Objects.requireNonNull(asking, "asking");
        int limit = limits.everywhere(asking.getUniqueId());
        messages.send(
                asking,
                Keys.PLOT_SLOT_HELD,
                Text.placeholder("held", String.valueOf(buying.held(asking.getUniqueId()))),
                Text.placeholder(
                        "owned",
                        String.valueOf(plots.ownedBy(asking.getUniqueId()).size())),
                Text.placeholder("limit", limit <= 0 ? noLimit(asking) : String.valueOf(limit)));
        Optional<Money> next = buying.nextPrice(asking.getUniqueId());
        if (next.isEmpty()) {
            messages.send(asking, Keys.PLOT_SLOT_NOT_FOR_SALE);
            return;
        }
        messages.send(
                asking, Keys.PLOT_SLOT_NEXT, Text.placeholder("price", ReadableMoney.of(next.get(), messages, asking)));
    }

    public void buy(Player buyer) {
        Objects.requireNonNull(buyer, "buyer");
        Optional<Money> price = buying.nextPrice(buyer.getUniqueId());
        if (refusedBeforeTheCharge(buyer, price)) {
            return;
        }
        Currency currency = currencies.find(price.get().currency()).orElse(null);
        if (currency == null || !currency.isReady()) {
            messages.send(
                    buyer,
                    Keys.PLOT_SLOT_NOT_READY,
                    Text.placeholder("currency", ReadableMoney.name(price.get().currency(), messages, buyer)));
            logger.warn(
                    "event=slot_currency_missing currency={}",
                    price.get().currency().id());
            return;
        }
        new Payments(scheduler).charge(buyer, currency, price.get(), paid -> {
            if (!Boolean.TRUE.equals(paid)) {
                messages.send(
                        buyer,
                        Keys.PLOT_SLOT_NOT_ENOUGH,
                        Text.placeholder("price", ReadableMoney.of(price.get(), messages, buyer)));
                return;
            }
            said(buyer, buying.buy(buyer.getUniqueId(), asked -> true), price.get(), currency);
        });
    }

    private boolean refusedBeforeTheCharge(Player buyer, Optional<Money> price) {
        if (price.isEmpty()) {
            messages.send(buyer, Keys.PLOT_SLOT_NOT_FOR_SALE);
            return true;
        }
        java.util.OptionalInt full = buying.full(buyer.getUniqueId());
        if (full.isPresent()) {
            messages.send(buyer, Keys.PLOT_SLOT_AT_LIMIT, Text.placeholder("most", String.valueOf(full.getAsInt())));
            return true;
        }
        return false;
    }

    private String noLimit(Player reader) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(messages.render(reader, Keys.PLOT_SLOT_NO_LIMIT));
    }

    private void putBack(Player buyer, Currency currency, Money price, String why) {
        new Payments(scheduler).pay(buyer, currency, price, back -> {
            if (!Boolean.TRUE.equals(back)) {
                logger.warn("event=slot_refund_failed player={} price={} reason={}", buyer.getUniqueId(), price, why);
            }
        });
    }

    private void said(Player buyer, BuyASlot.Outcome outcome, Money price, Currency currency) {
        switch (outcome) {
            case BuyASlot.Outcome.Bought bought ->
                messages.send(
                        buyer,
                        Keys.PLOT_SLOT_BOUGHT,
                        Text.placeholder("held", String.valueOf(bought.held())),
                        Text.placeholder("price", ReadableMoney.of(bought.price(), messages, buyer)));
            case BuyASlot.Outcome.AtTheLimit full -> {
                putBack(buyer, currency, price, "at-the-limit");
                messages.send(buyer, Keys.PLOT_SLOT_AT_LIMIT, Text.placeholder("most", String.valueOf(full.most())));
            }
            case BuyASlot.Outcome.NotForSale none -> {
                putBack(buyer, currency, price, "not-for-sale");
                messages.send(buyer, Keys.PLOT_SLOT_NOT_FOR_SALE);
            }
            case BuyASlot.Outcome.CannotAfford poor ->
                messages.send(
                        buyer,
                        Keys.PLOT_SLOT_NOT_ENOUGH,
                        Text.placeholder("price", ReadableMoney.of(poor.price(), messages, buyer)));
        }
    }
}
