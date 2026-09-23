package com.uxplima.plots.adapter.outbound.currency;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A balance read through a placeholder is never read as more than the player holds.
 *
 * <p>Every comma used to be dropped, so a Turkish expansion's {@code 12,50} read as twelve hundred and fifty, and
 * the take that trusted it ran the operator's command for a price the player could not pay. A debt threw out of
 * the payment instead, because a money cannot be negative. The reading now takes the later of two separators as
 * the decimal one, a repeated separator as grouping, and an ambiguous single one the smaller way.
 */
final class PlaceholderCurrencyTest {

    private static final CurrencyId COINS = new CurrencyId("coins");

    private final UUID player = UUID.randomUUID();
    private final List<String> ran = new ArrayList<>();

    @Test
    @DisplayName("the plain number, English grouping and Turkish grouping all read the same amount")
    void theShapesAnExpansionAnswersIn() {
        assertThat(PlaceholderCurrency.amountIn("1234.56")).isEqualByComparingTo("1234.56");
        assertThat(PlaceholderCurrency.amountIn("1,234.56")).isEqualByComparingTo("1234.56");
        assertThat(PlaceholderCurrency.amountIn("1.234,56")).isEqualByComparingTo("1234.56");
        assertThat(PlaceholderCurrency.amountIn("1.234.567")).isEqualByComparingTo("1234567");
        assertThat(PlaceholderCurrency.amountIn("$ 1,234.56 coins")).isEqualByComparingTo("1234.56");
    }

    @Test
    @DisplayName("a Turkish twelve and a half is twelve and a half, never twelve hundred and fifty")
    void aDecimalCommaIsNotGrouping() {
        assertThat(PlaceholderCurrency.amountIn("12,50")).isEqualByComparingTo("12.50");
    }

    @Test
    @DisplayName("a single separator that could be either is read the smaller way")
    void theAmbiguousOneReadsSmall() {
        assertThat(PlaceholderCurrency.amountIn("1,234")).isEqualByComparingTo("1.234");
        assertThat(PlaceholderCurrency.amountIn("1.234")).isEqualByComparingTo("1.234");
    }

    @Test
    @DisplayName("a debt, an empty answer and an unresolved placeholder all hold nothing")
    void nothingToSpend() {
        assertThat(PlaceholderCurrency.amountIn("-50")).isZero();
        assertThat(PlaceholderCurrency.amountIn("")).isZero();
        assertThat(PlaceholderCurrency.amountIn("%myeconomy_balance%")).isZero();
    }

    @Test
    @DisplayName("a player with twelve and a half is refused a price of a thousand, and no command runs")
    void theTakeTrustsTheReading() {
        PlaceholderCurrency custom = currency("12,50");

        assertThat(custom.take(player, new Money(COINS, BigDecimal.valueOf(1000))))
                .isFalse();
        assertThat(ran).isEmpty();
        assertThat(custom.take(player, new Money(COINS, BigDecimal.TEN))).isTrue();
        assertThat(ran).containsExactly("eco take " + player + " 10.00");
    }

    @Test
    @DisplayName("a player in debt is refused, and the payment does not throw")
    void aDebtIsRefused() {
        assertThat(currency("-50").take(player, new Money(COINS, BigDecimal.ONE)))
                .isFalse();
        assertThat(ran).isEmpty();
    }

    private PlaceholderCurrency currency(String balance) {
        return new PlaceholderCurrency(
                COINS,
                "%eco_balance%",
                "eco give {player} {amount}",
                "eco take {player} {amount}",
                (who, placeholder) -> balance,
                ran::add);
    }
}
