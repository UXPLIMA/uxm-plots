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

@NullMarked
public final class WhatTheyOwn {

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

        public boolean freeToAll() {
            return permission.isBlank() && price == null;
        }
    }

    @NullMarked
    public sealed interface Bought {

        record Paid(Unlock unlock, Money price) implements Bought {}

        record AlreadyTheirs(String kind, String entry) implements Bought {}

        record NotForSale(String kind, String entry) implements Bought {}

        record CannotAfford(Money price) implements Bought {}
    }

    private final UnlockRepository unlocks;
    private final BiPredicate<UUID, String> holdsNode;

    private final BiPredicate<UUID, String> earnedByLevel;

    private final Clock clock;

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

    public java.util.List<Unlock> everything(UUID player) {
        Objects.requireNonNull(player, "player");
        return unlocks.of(player);
    }

    public boolean owns(UUID player, String kind, String entry) {
        Objects.requireNonNull(player, "player");
        return unlocks.has(player, kind, entry);
    }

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
