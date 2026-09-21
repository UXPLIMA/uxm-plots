package com.uxplima.plots.adapter.outbound.currency;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

import org.bukkit.Server;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.hook.economy.EconomyBridge;

/**
 * Money held by whichever economy plugin the server runs.
 *
 * <p>One line in the file covers Essentials, CMI and everything else, because the bridge underneath is
 * uxmLib's: it resolves classic Vault first and VaultUnlocked after it, and hands back a dummy when neither
 * is there. That is a mechanism and it belongs in the library. What is here is this plugin's own answer to
 * "what is a currency", which is a game rule and belongs here.
 *
 * <p>Vault holds one balance, so there is no currency inside it to name. A file that names one is answered
 * in the console rather than obeyed: Vault's two argument calls take a *world* name, and a plugin that
 * passed a currency there would read and take from that player's balance in a world of that name.
 *
 * <p>Reads and writes may block on the economy plugin, so every call arrives on the async lane. The port
 * says so and nothing here checks it again.
 */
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

    /**
     * Vault reaches a player who is not online, through its offline player.
     *
     * <p>Which is the whole reason this is the shipped default: a builder tipped while they are asleep is
     * paid, rather than owed something this plugin would then have to remember.
     */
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
        return new Money(id, BigDecimal.valueOf(economy.balance(server.getOfflinePlayer(player))));
    }

    @Override
    public boolean take(UUID player, Money amount) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(amount, "amount");
        // Asked before taken. A withdraw that fails halfway is a thing Vault implementations have done, and
        // the check costs one read on a lane where a read is already the cost of being here.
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
