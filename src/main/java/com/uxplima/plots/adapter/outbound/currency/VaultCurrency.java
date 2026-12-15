package com.uxplima.plots.adapter.outbound.currency;

import java.util.Objects;
import java.util.UUID;

import org.bukkit.Server;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.hook.economy.EconomyBridge;

public final class VaultCurrency implements Currency {

    private final CurrencyId id;
    private final EconomyBridge economy;
    private final Server server;

    public VaultCurrency(CurrencyId id, EconomyBridge economy, Server server) {
        this.id = Objects.requireNonNull(id, "id");
        this.economy = Objects.requireNonNull(economy, "economy");
        this.server = Objects.requireNonNull(server, "server");
    }

    @Override
    public CurrencyId id() {
        return id;
    }

    @Override
    public boolean isReady() {
        return economy.isPresent();
    }

    @Override
    public boolean paysOffline() {
        return true;
    }

    @Override
    public boolean isWhole() {
        return false;
    }

    @Override
    public Money balanceOf(UUID player) {
        Objects.requireNonNull(player, "player");
        return Balances.spendable(id, economy.balance(server.getOfflinePlayer(player)));
    }

    @Override
    public boolean take(UUID player, Money amount) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(amount, "amount");
        if (!economy.has(server.getOfflinePlayer(player), amount.toDouble())) {
            return false;
        }
        return economy.withdraw(server.getOfflinePlayer(player), amount.toDouble());
    }

    @Override
    public boolean give(UUID player, Money amount) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(amount, "amount");
        return economy.deposit(server.getOfflinePlayer(player), amount.toDouble());
    }
}
