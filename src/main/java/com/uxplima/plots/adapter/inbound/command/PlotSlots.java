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

/**
 * Reading how much room somebody has, and buying another plot's worth of it.
 *
 * <p>The line they read says three numbers and they are three different things: what they bought, what
 * they hold, and what they may hold. Somebody who has bought five and cannot claim is somebody whose rank
 * changed, and one line with all three is the only way they find that out without asking staff.
 */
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

    /** What they have bought, what they hold and what they may hold. */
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

    /**
     * Buy one.
     *
     * <p>The refusals come first and the money moves before the slot is written, which is the order
     * everything in this plugin that takes money uses.
     */
    public void buy(Player buyer) {
        Objects.requireNonNull(buyer, "buyer");
        Optional<Money> price = buying.nextPrice(buyer.getUniqueId());
        if (refusedBeforeTheCharge(buyer, price)) {
            return;
        }
        Currency currency = currencies.find(price.get().currency()).orElse(null);
        if (currency == null || !currency.isReady()) {
            // They are for sale. What is wrong is the server, and a buyer told otherwise never asks again.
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

    /**
     * Say no before any money moves, when the answer is already no.
     *
     * <p>A player at the limit used to be charged, told no by the buy, and paid back, on every try. The
     * refund is a second payment and it can fail, so the one refusal known in advance is made here.
     */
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

    /** The word for a player with no limit, in their own language. */
    private String noLimit(Player reader) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(messages.render(reader, Keys.PLOT_SLOT_NO_LIMIT));
    }

    /**
     * Hand the money back, and write it down when it did not go back.
     *
     * <p>Both of these run after the buyer has already been charged, so the money is theirs and this is
     * the only line that returns it. <b>The answer used to be thrown away.</b> A refund that failed left
     * the player paid up for a slot they never got, with nothing anywhere saying so: not a message, not a
     * line in the console, and no way for the operator to find it except a player who noticed.
     *
     * <p>Nothing remembers the debt, for the reason nothing anywhere here does. It is written down with
     * the name of the player, the amount and which refusal it was, which is what an operator needs to put
     * one right by hand.
     */
    private void putBack(Player buyer, Currency currency, Money price, String why) {
        new Payments(scheduler).pay(buyer, currency, price, back -> {
            if (!Boolean.TRUE.equals(back)) {
                logger.warn("event=slot_refund_failed player={} price={} reason={}", buyer.getUniqueId(), price, why);
            }
        });
    }

    /** What came of it, with the money handed back when the slot did not happen after all. */
    private void said(Player buyer, BuyASlot.Outcome outcome, Money price, Currency currency) {
        switch (outcome) {
            case BuyASlot.Outcome.Bought bought ->
                messages.send(
                        buyer,
                        Keys.PLOT_SLOT_BOUGHT,
                        Text.placeholder("held", String.valueOf(bought.held())),
                        Text.placeholder("price", ReadableMoney.of(bought.price(), messages, buyer)));
            case BuyASlot.Outcome.AtTheLimit full -> {
                // They reached the cap between being charged and being written, which one more click in
                // the same second does. Their money goes straight back rather than being remembered.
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
