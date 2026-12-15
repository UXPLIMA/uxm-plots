package com.uxplima.plots.adapter.outbound.currency;

import java.util.Objects;
import java.util.UUID;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.condition.Wallet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class TreasuryCurrency implements Currency {

    private final CurrencyId id;
    private final Wallet wallet;
    private final Server server;

    private final String named;

    public TreasuryCurrency(CurrencyId id, Wallet wallet, Server server, String named) {
        this.id = Objects.requireNonNull(id, "id");
        this.wallet = Objects.requireNonNull(wallet, "wallet");
        this.server = Objects.requireNonNull(server, "server");
        this.named = Objects.requireNonNull(named, "named");
    }

    @Override
    public CurrencyId id() {
        return id;
    }

    @Override
    public boolean isReady() {
        return true;
    }

    @Override
    public boolean paysOffline() {
        return false;
    }

    @Override
    public boolean livesInThePlayer() {
        return false;
    }

    @Override
    public boolean isWhole() {
        return false;
    }

    @Override
    public Money balanceOf(UUID player) {
        Objects.requireNonNull(player, "player");
        @Nullable Player here = server.getPlayer(player);
        if (here == null) {
            return Money.zero(id);
        }
        return Balances.spendable(id, wallet.balance(here, named));
    }

    @Override
    public boolean take(UUID player, Money amount) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(amount, "amount");
        @Nullable Player here = server.getPlayer(player);
        return here != null && wallet.withdraw(here, named, amount.toDouble());
    }

    @Override
    public boolean give(UUID player, Money amount) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(amount, "amount");
        @Nullable Player here = server.getPlayer(player);
        return here != null && wallet.deposit(here, named, amount.toDouble());
    }
}
