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

@NullMarked
public final class Shop {

    private final Shelves shelves;
    private final WhatTheyOwn owning;
    private final Currencies currencies;
    private final Messages messages;
    private final Scheduler scheduler;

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

    @NullMarked
    public record Row(Offer entry, boolean owned, boolean granted) {

        public Row {
            Objects.requireNonNull(entry, "entry");
        }

        public String kind() {
            return entry.kind();
        }

        public boolean usable() {
            return owned || granted || entry.freeToAll();
        }

        public boolean buyable() {
            return !owned && entry.costs().isPresent();
        }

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

    public java.util.Optional<Offer> offer(String kind, String id) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        return shelves.find(kind, id);
    }

    public List<String> kinds() {
        return shelves.kinds();
    }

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

    public void buy(Player shopper, String kind, String id) {
        buy(shopper, kind, id, () -> {});
    }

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
            messages.send(
                    shopper,
                    Keys.SHOP_ALREADY_YOURS,
                    Text.placeholder(
                            "word", com.uxplima.plots.adapter.outbound.EntryWords.of(entry.word(), messages, shopper)));
            return;
        }
        Currency currency = currencies.find(price.currency()).orElse(null);
        if (currency == null || !currency.isReady()) {
            messages.send(
                    shopper,
                    Keys.SHOP_CANNOT_BE_PAID,
                    Text.placeholder("currency", ReadableMoney.name(price.currency(), messages, shopper)));
            return;
        }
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

    private WhatTheyOwn.Bought answer(Player shopper, String kind, Offer entry) {
        WhatTheyOwn.Bought bought = owning.buy(
                shopper.getUniqueId(),
                new WhatTheyOwn.OnOffer(kind, entry.id(), entry.permission(), entry.price()),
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
