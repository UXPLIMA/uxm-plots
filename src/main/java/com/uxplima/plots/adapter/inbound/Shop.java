package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.PersonalityCatalogue;
import com.uxplima.plots.application.WhatTheyOwn;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.personality.Kind;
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
 */
@NullMarked
public final class Shop {

    private final PersonalityCatalogue catalogue;
    private final WhatTheyOwn owning;
    private final Currencies currencies;
    private final Messages messages;
    private final Scheduler scheduler;

    public Shop(
            PersonalityCatalogue catalogue,
            WhatTheyOwn owning,
            Currencies currencies,
            Messages messages,
            Scheduler scheduler) {
        this.catalogue = Objects.requireNonNull(catalogue, "catalogue");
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
    public record Row(Kind kind, PersonalityCatalogue.Entry entry, boolean owned, boolean granted) {

        public Row {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(entry, "entry");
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
    public List<Row> rows(Player shopper, Kind kind) {
        Objects.requireNonNull(shopper, "shopper");
        Objects.requireNonNull(kind, "kind");
        List<Row> found = new java.util.ArrayList<>();
        for (PersonalityCatalogue.Entry entry : catalogue.of(kind)) {
            found.add(new Row(
                    kind,
                    entry,
                    owning.owns(shopper.getUniqueId(), kind.id(), entry.id()),
                    !entry.permission().isBlank() && shopper.hasPermission(entry.permission())));
        }
        return List.copyOf(found);
    }

    /** What the operator sells of one kind, with what each costs and whether this player has it. */
    public void show(Player shopper, Kind kind) {
        Objects.requireNonNull(shopper, "shopper");
        Objects.requireNonNull(kind, "kind");

        List<PersonalityCatalogue.Entry> entries = catalogue.of(kind);
        messages.send(shopper, Keys.SHOP_HEADER, Text.placeholder("kind", kind.id()));
        if (entries.isEmpty()) {
            messages.send(shopper, Keys.SHOP_NONE);
            return;
        }
        for (PersonalityCatalogue.Entry entry : entries) {
            messages.send(
                    shopper,
                    lineFor(shopper, kind, entry),
                    Text.placeholder("id", entry.id()),
                    Text.placeholder("word", entry.word()),
                    Text.placeholder("price", entry.costs().map(Money::toString).orElse("")));
        }
    }

    /**
     * Buy one thing.
     *
     * <p>Called from the async lane, because it reads the unlock store and a wallet.
     */
    public void buy(Player shopper, Kind kind, String id) {
        Objects.requireNonNull(shopper, "shopper");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");

        Optional<PersonalityCatalogue.Entry> found = catalogue.find(kind, id);
        if (found.isEmpty()) {
            messages.send(shopper, Keys.SHOP_NO_SUCH, Text.placeholder("input", id));
            return;
        }
        PersonalityCatalogue.Entry entry = found.get();
        Money price = entry.costs().orElse(null);
        if (price == null) {
            messages.send(shopper, Keys.SHOP_NOT_FOR_SALE, Text.placeholder("word", entry.word()));
            return;
        }
        Currency currency = currencies.find(price.currency()).orElse(null);
        if (currency == null || !currency.isReady()) {
            // Told rather than attempted. A currency this server cannot use is an operator's mistake, and
            // the player reading it should be told nothing was taken rather than watching a payment fail.
            messages.send(
                    shopper,
                    Keys.SHOP_CANNOT_BE_PAID,
                    Text.placeholder("currency", price.currency().id()));
            return;
        }
        // The lane the money lives on, which is the player's own region for a currency that lives inside
        // them and the async lane for one that lives in a database. Payments knows which; nothing here does.
        new Payments(scheduler).charge(shopper, currency, price, paid -> answer(shopper, kind, entry, paid));
    }

    /** What to say once the wallet has answered, and the unlock written when it said yes. */
    private void answer(Player shopper, Kind kind, PersonalityCatalogue.Entry entry, boolean paid) {
        if (!paid) {
            messages.send(
                    shopper,
                    Keys.SHOP_NOT_ENOUGH,
                    Text.placeholder("price", entry.costs().map(Money::toString).orElse("")));
            return;
        }
        WhatTheyOwn.Bought bought = owning.buy(
                shopper.getUniqueId(),
                new WhatTheyOwn.OnOffer(kind.id(), entry.id(), entry.permission(), entry.price()),
                // The money has already moved, so this says yes: the payment is the step above, and the
                // use case's own ordering is what protects a caller that has not paid yet.
                price -> true);
        switch (bought) {
            case WhatTheyOwn.Bought.Paid done ->
                messages.send(
                        shopper,
                        Keys.SHOP_BOUGHT,
                        Text.placeholder("word", entry.word()),
                        Text.placeholder("price", done.price().toString()));
            case WhatTheyOwn.Bought.AlreadyTheirs theirs ->
                messages.send(shopper, Keys.SHOP_ALREADY_YOURS, Text.placeholder("word", entry.word()));
            case WhatTheyOwn.Bought.NotForSale none ->
                messages.send(shopper, Keys.SHOP_NOT_FOR_SALE, Text.placeholder("word", entry.word()));
            case WhatTheyOwn.Bought.CannotAfford poor ->
                messages.send(
                        shopper,
                        Keys.SHOP_NOT_ENOUGH,
                        Text.placeholder("price", poor.price().toString()));
        }
    }

    /** Which line a row reads as: owned, granted, on sale, or free to everybody. */
    private Keys lineFor(Player shopper, Kind kind, PersonalityCatalogue.Entry entry) {
        if (entry.freeToAll()) {
            return Keys.SHOP_LINE_FREE;
        }
        if (owning.owns(shopper.getUniqueId(), kind.id(), entry.id())) {
            return Keys.SHOP_LINE_OWNED;
        }
        if (!entry.permission().isBlank() && shopper.hasPermission(entry.permission())) {
            return Keys.SHOP_LINE_GRANTED;
        }
        return entry.costs().isPresent() ? Keys.SHOP_LINE_FOR_SALE : Keys.SHOP_LINE_LOCKED;
    }
}
