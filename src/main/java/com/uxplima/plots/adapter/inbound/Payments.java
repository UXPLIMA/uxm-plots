package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.function.Consumer;

import org.bukkit.entity.Player;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class Payments {

    private final Scheduler scheduler;

    public Payments(Scheduler scheduler) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    public void charge(Player payer, Currency currency, Money amount, Consumer<Boolean> then) {
        move(payer, currency, () -> currency.take(payer.getUniqueId(), amount), then);
    }

    public void pay(Player payee, Currency currency, Money amount, Consumer<Boolean> then) {
        move(payee, currency, () -> currency.give(payee.getUniqueId(), amount), then);
    }

    public void payMaybeAway(
            java.util.UUID payee, org.bukkit.Server server, Currency currency, Money amount, Consumer<Boolean> then) {
        maybeAway(
                payee,
                server,
                currency,
                () -> currency.give(payee, amount),
                (here, said) -> pay(here, currency, amount, said),
                then);
    }

    public void chargeMaybeAway(
            java.util.UUID payer, org.bukkit.Server server, Currency currency, Money amount, Consumer<Boolean> then) {
        maybeAway(
                payer,
                server,
                currency,
                () -> currency.take(payer, amount),
                (here, said) -> charge(here, currency, amount, said),
                then);
    }

    private void maybeAway(
            java.util.UUID who,
            org.bukkit.Server server,
            Currency currency,
            java.util.function.BooleanSupplier offLane,
            java.util.function.BiConsumer<Player, Consumer<Boolean>> onTheirOwnLane,
            Consumer<Boolean> then) {
        Objects.requireNonNull(who, "who");
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(then, "then");
        if (currency.paysOffline()) {
            offLane(offLane, then);
            return;
        }
        scheduler.global(() -> {
            Player here = server.getPlayer(who);
            if (here == null) {
                scheduler.async(() -> then.accept(false));
                return;
            }
            onTheirOwnLane.accept(here, then);
        });
    }

    public void balanceMaybeAway(
            java.util.UUID who,
            org.bukkit.Server server,
            Currency currency,
            Consumer<com.uxplima.plots.domain.Money> then) {
        Objects.requireNonNull(who, "who");
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(then, "then");
        java.util.function.Supplier<com.uxplima.plots.domain.Money> reading = () -> currency.balanceOf(who);
        if (currency.paysOffline()) {
            offLane(reading, then);
            return;
        }
        scheduler.global(() -> {
            Player here = server.getPlayer(who);
            if (here == null) {
                scheduler.async(() -> then.accept(com.uxplima.plots.domain.Money.zero(currency.id())));
                return;
            }
            if (!currency.livesInThePlayer()) {
                offLane(reading, then);
                return;
            }
            scheduler.entity(here, () -> {
                com.uxplima.plots.domain.Money held = reading.get();
                scheduler.async(() -> then.accept(held));
            });
        });
    }

    private <T> void offLane(java.util.function.Supplier<T> reading, Consumer<T> then) {
        scheduler.async(() -> then.accept(reading.get()));
    }

    private void offLane(java.util.function.BooleanSupplier moving, Consumer<Boolean> then) {
        scheduler.async(() -> then.accept(moving.getAsBoolean()));
    }

    private void move(
            Player who, Currency currency, java.util.function.BooleanSupplier moving, Consumer<Boolean> then) {
        Objects.requireNonNull(who, "who");
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(then, "then");
        if (!currency.livesInThePlayer()) {
            offLane(moving, then);
            return;
        }
        scheduler.entity(who, () -> {
            boolean moved = moving.getAsBoolean();
            scheduler.async(() -> then.accept(moved));
        });
    }
}
