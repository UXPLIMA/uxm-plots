package com.uxplima.plots.application;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiPredicate;

import com.uxplima.plots.application.port.UnlockRepository;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.shop.Unlock;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Whether a player may use something, and what it would take to own it.
 *
 * <p>Three ways of being allowed, and they are three ways rather than three halves of one gate.
 *
 * <p>It is free to everybody: the operator wrote no node and no price. It is granted: the operator put it
 * behind a node and gave that node to a rank. Or it is owned: the player bought it. An operator who sells a
 * disc to everybody and also grants it to a rank has written both, and both work, which is the whole reason
 * neither is written in terms of the other.
 *
 * <p>Buying is the only one that writes anything, and what it writes never expires and is never taken back.
 * A player who paid for a disc owns it on every plot they will ever hold.
 */
@NullMarked
public final class WhatTheyOwn {

    /** One thing on offer, as far as this cares: what it costs and who it was granted to. */
    public record OnOffer(
            String kind,
            String entry,
            String permission,
            @Nullable Money price) {

        public OnOffer {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(entry, "entry");
            Objects.requireNonNull(permission, "permission");
        }

        /** Whether the operator asked nothing for it at all. */
        public boolean freeToAll() {
            return permission.isBlank() && price == null;
        }
    }

    /** What happened when somebody tried to buy. */
    @NullMarked
    public sealed interface Bought {

        /** It is theirs now, and this is what it cost. */
        record Paid(Unlock unlock, Money price) implements Bought {}

        /** They already had it, so nothing was taken. */
        record AlreadyTheirs(String kind, String entry) implements Bought {}

        /** The operator does not sell it, which is not the same as not offering it. */
        record NotForSale(String kind, String entry) implements Bought {}

        /** They could not pay for it. Nothing was taken. */
        record CannotAfford(Money price) implements Bought {}
    }

    private final UnlockRepository unlocks;
    private final BiPredicate<UUID, String> holdsNode;

    /**
     * Whether a level has granted something, asked as {@code kind/entry}.
     *
     * <p>The fourth way of coming by an entry, and the only one that can be taken away again: a node is
     * held, a purchase is written down, a free entry is free, and a level is where a build stands today.
     * Nothing is stored for it, which is what an operator naming an entry on a rung means.
     */
    private final BiPredicate<UUID, String> earnedByLevel;

    private final Clock clock;

    /**
     * @param holdsNode whether a player holds a permission node, which only the server can answer
     */
    public WhatTheyOwn(
            UnlockRepository unlocks,
            BiPredicate<UUID, String> holdsNode,
            BiPredicate<UUID, String> earnedByLevel,
            Clock clock) {
        this.unlocks = Objects.requireNonNull(unlocks, "unlocks");
        this.holdsNode = Objects.requireNonNull(holdsNode, "holdsNode");
        this.earnedByLevel = Objects.requireNonNull(earnedByLevel, "earnedByLevel");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Whether this player may use this entry, by any of the four ways. */
    public boolean mayUse(UUID player, OnOffer offer) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(offer, "offer");
        if (offer.freeToAll()) {
            return true;
        }
        if (!offer.permission().isBlank() && holdsNode.test(player, offer.permission())) {
            return true;
        }
        if (earnedByLevel.test(player, offer.kind() + "/" + offer.entry())) {
            return true;
        }
        return unlocks.has(player, offer.kind(), offer.entry());
    }

    /** Everything one player has bought, oldest first, which is what a list command draws. */
    public java.util.List<Unlock> everything(UUID player) {
        Objects.requireNonNull(player, "player");
        return unlocks.of(player);
    }

    /** Whether they own it outright, which is what a shop draws differently from what they may use. */
    public boolean owns(UUID player, String kind, String entry) {
        Objects.requireNonNull(player, "player");
        return unlocks.has(player, kind, entry);
    }

    /**
     * Buy one thing.
     *
     * <p>The money moves through {@code pay}, which answers whether it went through. Nothing is written
     * until it has: an unlock written before the payment would be a shop that gives things away whenever a
     * wallet is briefly unreachable, and there is no way back from that.
     *
     * <p>Something already theirs costs nothing and is not an error. A player pressing a button twice is
     * the usual reason, and the second press must not take a second payment.
     */
    public Bought buy(UUID player, OnOffer offer, java.util.function.Predicate<Money> pay) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(offer, "offer");
        Objects.requireNonNull(pay, "pay");

        if (unlocks.has(player, offer.kind(), offer.entry())) {
            return new Bought.AlreadyTheirs(offer.kind(), offer.entry());
        }
        Money price = offer.price();
        if (price == null) {
            return new Bought.NotForSale(offer.kind(), offer.entry());
        }
        if (!pay.test(price)) {
            return new Bought.CannotAfford(price);
        }
        Unlock bought = new Unlock(player, offer.kind(), offer.entry(), clock.instant());
        unlocks.save(bought);
        return new Bought.Paid(bought, price);
    }
}
