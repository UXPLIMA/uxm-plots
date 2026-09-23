package com.uxplima.plots.adapter.outbound.currency;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.OfflinePlayer;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.hook.economy.EconomyBridge;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

/**
 * A Vault balance is read as what the player can spend, and a currency with no backing never moves money.
 *
 * <p>Vault answers in doubles, and an economy that lets a player into debt answers a negative one. That went
 * straight into a money, which cannot be negative, so reading an indebted player's balance threw: out of a payment,
 * and out of any window that asked whether they could afford a button. A balance is also cut down to the cent
 * rather than rounded up, so it is never half a cent more than the player holds.
 */
final class VaultCurrencyTest {

    private static final CurrencyId COINS = new CurrencyId("coins");

    private final Map<UUID, Double> balances = new HashMap<>();
    private final UUID player = UUID.randomUUID();

    private ServerMock server;
    private VaultCurrency coins;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        coins = new VaultCurrency(COINS, economy(), server);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a balance is read, taken from and paid into, and reaches a player who is away")
    void itMovesMoney() {
        balances.put(player, 50.0d);

        assertThat(coins.balanceOf(player)).isEqualTo(money("50"));
        assertThat(coins.take(player, money("20"))).isTrue();
        assertThat(coins.give(player, money("5"))).isTrue();
        assertThat(balances.get(player)).isEqualTo(35.0d);
        assertThat(coins.paysOffline()).isTrue();
    }

    @Test
    @DisplayName("a take the balance cannot cover is refused before anything is withdrawn")
    void aShortTakeIsRefused() {
        balances.put(player, 10.0d);

        assertThat(coins.take(player, money("20"))).isFalse();
        assertThat(balances.get(player)).isEqualTo(10.0d);
    }

    @Test
    @DisplayName("a player in debt holds nothing to spend, and the read does not throw")
    void aDebtReadsAsNothing() {
        balances.put(player, -75.5d);

        assertThat(coins.balanceOf(player)).isEqualTo(Money.zero(COINS));
    }

    @Test
    @DisplayName("a balance is cut down to the cent, never rounded up past what the player holds")
    void aBalanceIsNeverRoundedUp() {
        balances.put(player, 12.345d);

        assertThat(coins.balanceOf(player)).isEqualTo(money("12.34"));
    }

    @Test
    @DisplayName("a currency whose backing is missing reads nothing and never moves money")
    void notReadyNeverMoves() {
        NotReadyCurrency missing = new NotReadyCurrency(COINS, "Vault is not installed");

        assertThat(missing.isReady()).isFalse();
        assertThat(missing.balanceOf(player)).isEqualTo(Money.zero(COINS));
        assertThat(missing.take(player, money("1"))).isFalse();
        assertThat(missing.give(player, money("1"))).isFalse();
        assertThat(missing.why()).isEqualTo("Vault is not installed");
    }

    private static Money money(String amount) {
        return new Money(COINS, new BigDecimal(amount));
    }

    /** An economy of plain doubles, answering for any player it has a balance for. */
    private EconomyBridge economy() {
        return new EconomyBridge() {
            @Override
            public double balance(OfflinePlayer who) {
                return balances.getOrDefault(who.getUniqueId(), 0.0d);
            }

            @Override
            public boolean has(OfflinePlayer who, double amount) {
                return balance(who) >= amount;
            }

            @Override
            public boolean withdraw(OfflinePlayer who, double amount) {
                balances.merge(who.getUniqueId(), -amount, Double::sum);
                return true;
            }

            @Override
            public boolean deposit(OfflinePlayer who, double amount) {
                balances.merge(who.getUniqueId(), amount, Double::sum);
                return true;
            }

            @Override
            public boolean isPresent() {
                return true;
            }

            @Override
            public String format(double amount) {
                return String.valueOf(amount);
            }

            @Override
            public String currencySymbol() {
                return "";
            }

            @Override
            public String currencyNameSingular() {
                return "coin";
            }

            @Override
            public String currencyNamePlural() {
                return "coins";
            }
        };
    }
}
