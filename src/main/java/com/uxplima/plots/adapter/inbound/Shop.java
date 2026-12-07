package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.ReadableMoney;
import com.uxplima.plots.application.WhatTheyOwn;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.Shelves;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.shop.Offer;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * The till: reading what is for sale and buying one of it.
 *
 * <p>The money moves before the unlock is written, and the unlock is written only if it moved. An unlock
 * written first would be a shop that gives things away whenever a wallet is briefly unreachable, and there
 * is no way back from that: there is no delete in the unlock store and there should not be.
 *
 * <p>Every refusal happens before anything is taken. A player whose money went and whose disc did not
 * arrive forgives nothing, and the order here is the same one a plot purchase and a tip already use.
 *
 * <p><b>That sentence was not true.</b> Whether the thing was already theirs was asked only by the use
 * case, after the money had moved, so the second press on something bought charged again and answered
 * that it was already theirs. The use case's own rule, that a second press takes no second payment, was
 * the one thing the till skipped. It is asked first now, and a second press that races the first past
 * that question has its money put back.
 */
@NullMarked
public final class Shop {

    private final Shelves shelves;
    private final WhatTheyOwn owning;
    private final Currencies currencies;
    private final Messages messages;
    private final Scheduler scheduler;

    /** Where money that could not be put back is written, with what an operator needs to repay it. */
    private final org.slf4j.Logger logger;

    public Shop(
            Shelves shelves,
            WhatTheyOwn owning,
            Currencies currencies,
            Messages messages,
            Scheduler scheduler,
            org.slf4j.Logger logger) {
        this.logger = Objects.requireNonNull(logger, "logger");
        this.shelves = Objects.requireNonNull(shelves, "shelves");
        this.owning = Objects.requireNonNull(owning, "owning");
        this.currencies = Objects.requireNonNull(currencies, "currencies");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    /**
     * One row of a shop: something on offer and how this player stands to it.
     *
     * <p>Worked out when the row is drawn rather than stored, like everything else here. What somebody
     * owns changes the moment they buy, and a row built at the moment the window opened would say "not
     * yours" on the thing they have just bought.
     */
    @NullMarked
    public record Row(Offer entry, boolean owned, boolean granted) {

        public Row {
            Objects.requireNonNull(entry, "entry");
        }

        /** The namespace this row is sold under, which a window and the till both name. */
        public String kind() {
            return entry.kind();
        }

        /** Whether this player may use it, by any of the three ways. */
        public boolean usable() {
            return owned || granted || entry.freeToAll();
        }

        /** Whether there is anything to buy here: it is for sale and they have not got it. */
        public boolean buyable() {
            return !owned && entry.costs().isPresent();
        }

        /** One word for how they stand to it, which is what a window draws differently. */
        public String state() {
            if (owned) {
                return "owned";
            }
            if (granted) {
                return "granted";
            }
            if (entry.freeToAll()) {
                return "free";
            }
            return entry.costs().isPresent() ? "for-sale" : "locked";
        }
    }

    /** Every row of one kind, as this player stands to them right now. */
    public List<Row> rows(Player shopper, String kind) {
        Objects.requireNonNull(shopper, "shopper");
        Objects.requireNonNull(kind, "kind");
        List<Row> found = new java.util.ArrayList<>();
        for (Offer entry : shelves.of(kind)) {
            found.add(new Row(
                    entry,
                    owning.owns(shopper.getUniqueId(), kind, entry.id()),
                    !entry.permission().isBlank() && shopper.hasPermission(entry.permission())));
        }
        return List.copyOf(found);
    }

    /** One thing on offer, by the shelf and the id it is sold under, or empty when nobody sells it any more. */
    public java.util.Optional<Offer> offer(String kind, String id) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        return shelves.find(kind, id);
    }

    /** Every kind this server sells anything of, which a window draws a button per. */
    public List<String> kinds() {
        return shelves.kinds();
    }

    /** What the operator sells of one kind, with what each costs and whether this player has it. */
    public void show(Player shopper, String kind) {
        Objects.requireNonNull(shopper, "shopper");
        Objects.requireNonNull(kind, "kind");

        List<Offer> entries = shelves.of(kind);
        messages.send(shopper, Keys.SHOP_HEADER, Text.placeholder("kind", kind));
        if (entries.isEmpty()) {
            messages.send(shopper, Keys.SHOP_NONE);
            return;
        }
        for (Offer entry : entries) {
            messages.send(
                    shopper,
                    lineFor(shopper, kind, entry),
                    Text.placeholder("id", entry.id()),
                    Text.placeholder(
                            "word", com.uxplima.plots.adapter.outbound.EntryWords.of(entry.word(), messages, shopper)),
                    Text.placeholder(
                            "price",
                            entry.costs()
                                    .map(money -> ReadableMoney.of(money, messages, shopper))
                                    .orElse("")));
        }
    }

    /**
     * Buy one thing.
     *
     * <p>Called from the async lane, because it reads the unlock store and a wallet.
     */
    public void buy(Player shopper, String kind, String id) {
        buy(shopper, kind, id, () -> {});
    }

    /**
     * Buy one thing, and run {@code bought} once it is theirs.
     *
     * <p>{@code bought} runs on whatever lane the purchase finished on, so a window that redraws from it hops
     * to the player's own thread first.
     */
    public void buy(Player shopper, String kind, String id, Runnable bought) {
        Objects.requireNonNull(shopper, "shopper");
        Objects.requireNonNull(bought, "bought");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");

        Optional<Offer> found = shelves.find(kind, id);
        if (found.isEmpty()) {
            messages.send(shopper, Keys.SHOP_NO_SUCH, Text.placeholder("input", id));
            return;
        }
        Offer entry = found.get();
        Money price = entry.costs().orElse(null);
        if (price == null) {
            messages.send(
                    shopper,
                    Keys.SHOP_NOT_FOR_SALE,
                    Text.placeholder(
                            "word", com.uxplima.plots.adapter.outbound.EntryWords.of(entry.word(), messages, shopper)));
            return;
        }
        if (owning.owns(shopper.getUniqueId(), kind, entry.id())) {
            // Asked before the money, because asked after it the answer comes too late to keep it.
            messages.send(
                    shopper,
                    Keys.SHOP_ALREADY_YOURS,
                    Text.placeholder(
                            "word", com.uxplima.plots.adapter.outbound.EntryWords.of(entry.word(), messages, shopper)));
            return;
        }
        Currency currency = currencies.find(price.currency()).orElse(null);
        if (currency == null || !currency.isReady()) {
            // Told rather than attempted. A currency this server cannot use is an operator's mistake, and
            // the player reading it should be told nothing was taken rather than watching a payment fail.
            messages.send(
                    shopper,
                    Keys.SHOP_CANNOT_BE_PAID,
                    Text.placeholder("currency", ReadableMoney.name(price.currency(), messages, shopper)));
            return;
        }
        // The lane the money lives on, which is the player's own region for a currency that lives inside
        // them and the async lane for one that lives in a database. Payments knows which; nothing here does.
        Payments payments = new Payments(scheduler);
        payments.charge(shopper, currency, price, paid -> {
            if (!paid) {
                messages.send(
                        shopper,
                        Keys.SHOP_NOT_ENOUGH,
                        Text.placeholder("price", ReadableMoney.of(price, messages, shopper)));
                return;
            }
            WhatTheyOwn.Bought answered = answer(shopper, kind, entry);
            if (answered instanceof WhatTheyOwn.Bought.Paid) {
                bought.run();
            } else {
                putBack(shopper, currency, price, payments, answered);
            }
        });
    }

    /**
     * Hand the money back for something that was paid for and not bought.
     *
     * <p>Two presses in the same moment both pass the question asked before the money, and the second one
     * learns it was already theirs only once it has paid.
     */
    private void putBack(Player shopper, Currency currency, Money price, Payments payments, WhatTheyOwn.Bought why) {
        payments.pay(shopper, currency, price, back -> {
            if (!Boolean.TRUE.equals(back)) {
                logger.warn(
                        "event=shop_refund_failed player={} price={} because={}",
                        shopper.getUniqueId(),
                        price,
                        why.getClass().getSimpleName());
            }
        });
    }

    /** Write the unlock for something paid for, say what came of it, and hand the answer back. */
    private WhatTheyOwn.Bought answer(Player shopper, String kind, Offer entry) {
        WhatTheyOwn.Bought bought = owning.buy(
                shopper.getUniqueId(),
                new WhatTheyOwn.OnOffer(kind, entry.id(), entry.permission(), entry.price()),
                // The money has already moved, so this says yes: the payment is the step above, and the
                // use case's own ordering is what protects a caller that has not paid yet.
                price -> true);
        switch (bought) {
            case WhatTheyOwn.Bought.Paid done ->
                messages.send(
                        shopper,
                        Keys.SHOP_BOUGHT,
                        Text.placeholder(
                                "word",
                                com.uxplima.plots.adapter.outbound.EntryWords.of(entry.word(), messages, shopper)),
                        Text.placeholder("price", ReadableMoney.of(done.price(), messages, shopper)));
            case WhatTheyOwn.Bought.AlreadyTheirs theirs ->
                messages.send(
                        shopper,
                        Keys.SHOP_ALREADY_YOURS,
                        Text.placeholder(
                                "word",
                                com.uxplima.plots.adapter.outbound.EntryWords.of(entry.word(), messages, shopper)));
            case WhatTheyOwn.Bought.NotForSale none ->
                messages.send(
                        shopper,
                        Keys.SHOP_NOT_FOR_SALE,
                        Text.placeholder(
                                "word",
                                com.uxplima.plots.adapter.outbound.EntryWords.of(entry.word(), messages, shopper)));
            case WhatTheyOwn.Bought.CannotAfford poor ->
                messages.send(
                        shopper,
                        Keys.SHOP_NOT_ENOUGH,
                        Text.placeholder("price", ReadableMoney.of(poor.price(), messages, shopper)));
        }
        return bought;
    }

    /** Which line a row reads as: owned, granted, on sale, or free to everybody. */
    private Keys lineFor(Player shopper, String kind, Offer entry) {
        if (entry.freeToAll()) {
            return Keys.SHOP_LINE_FREE;
        }
        if (owning.owns(shopper.getUniqueId(), kind, entry.id())) {
            return Keys.SHOP_LINE_OWNED;
        }
        if (!entry.permission().isBlank() && shopper.hasPermission(entry.permission())) {
            return Keys.SHOP_LINE_GRANTED;
        }
        return entry.costs().isPresent() ? Keys.SHOP_LINE_FOR_SALE : Keys.SHOP_LINE_LOCKED;
    }
}
