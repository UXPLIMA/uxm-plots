package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

import org.bukkit.Server;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.Wallets;
import com.uxplima.plots.domain.Money;
import org.jspecify.annotations.NullMarked;

/**
 * The wallets a use case moves money through, answered by {@link Payments}.
 *
 * <p>Every movement is the may-be-away kind, because a use case knows players by id: the roster is read on
 * the global region, and the money moves on the lane the currency lives on. One seam choosing lanes rather
 * than one per use case, which is what {@link Payments} is for.
 */
@NullMarked
public final class PaymentWallets implements Wallets {

    private final Payments payments;
    private final Server server;

    public PaymentWallets(Payments payments, Server server) {
        this.payments = Objects.requireNonNull(payments, "payments");
        this.server = Objects.requireNonNull(server, "server");
    }

    @Override
    public void take(UUID who, Currency currency, Money amount, Consumer<Boolean> then) {
        payments.chargeMaybeAway(who, server, currency, amount, then);
    }

    @Override
    public void give(UUID who, Currency currency, Money amount, Consumer<Boolean> then) {
        payments.payMaybeAway(who, server, currency, amount, then);
    }

    @Override
    public void balance(UUID who, Currency currency, Consumer<Money> then) {
        payments.balanceMaybeAway(who, server, currency, then);
    }
}
