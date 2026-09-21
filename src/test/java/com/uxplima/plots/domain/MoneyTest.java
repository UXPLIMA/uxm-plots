package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * An amount and what it is an amount of.
 *
 * <p>The cases that matter are the ones a floating point number gets wrong and the one this plugin must
 * never do: convert. A server whose economy is in whole coins never notices the first; a server whose
 * economy is in fractions ends up a penny short once a thousand transactions.
 */
final class MoneyTest {

    private final CurrencyId coins = new CurrencyId("coins");
    private final CurrencyId diamonds = new CurrencyId("diamonds");

    @Nested
    @DisplayName("an amount")
    final class Amounts {

        @Test
        @DisplayName("adds without drifting, which a double does not")
        void addsWithoutDrifting() {
            Money tenth = new Money(coins, new BigDecimal("0.10"));
            Money total = Money.zero(coins);
            for (int index = 0; index < 10; index++) {
                total = total.plus(tenth);
            }

            assertThat(total.amount()).isEqualByComparingTo(BigDecimal.ONE);
            // The same sum in doubles is 0.9999999999999999, which is the defect this type exists to avoid.
            double drifting = 0.0d;
            for (int index = 0; index < 10; index++) {
                drifting += 0.1d;
            }
            assertThat(drifting).isNotEqualTo(1.0d);
        }

        @Test
        @DisplayName("is never negative, because money that owes itself is not money")
        void refusesANegative() {
            assertThatThrownBy(() -> new Money(coins, new BigDecimal("-1")))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(Money.parse("-1", coins)).isEmpty();
        }

        @Test
        @DisplayName("knows whether it is whole, which is what an item currency asks")
        void knowsWhetherItIsWhole() {
            assertThat(new Money(diamonds, new BigDecimal("3")).isWhole()).isTrue();
            assertThat(new Money(diamonds, new BigDecimal("3.00")).isWhole()).isTrue();
            assertThat(new Money(diamonds, new BigDecimal("3.50")).isWhole()).isFalse();
        }

        @Test
        @DisplayName("reads a number somebody typed, and refuses what is not one")
        void readsWhatWasTyped() {
            assertThat(Money.parse("  12.50  ", coins)).contains(new Money(coins, new BigDecimal("12.50")));
            assertThat(Money.parse("lots", coins)).isEmpty();
            assertThat(Money.parse("", coins)).isEmpty();
        }
    }

    @Nested
    @DisplayName("two currencies")
    final class Currencies {

        @Test
        @DisplayName("are never added, because there is no exchange rate here and there never will be")
        void refuseToBeAdded() {
            assertThatThrownBy(() -> new Money(coins, BigDecimal.ONE).plus(new Money(diamonds, BigDecimal.ONE)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("exchange rate");
        }

        @Test
        @DisplayName("sort grouped rather than interleaved, which is never a claim about what is worth more")
        void sortGrouped() {
            Money oneCoin = new Money(coins, BigDecimal.ONE);
            Money manyDiamonds = new Money(diamonds, new BigDecimal("999"));

            // The currency decides, and the amount never gets a say across two of them. One coin comes
            // before nine hundred diamonds because "coins" comes before "diamonds", and that is all it says.
            assertThat(oneCoin.compareTo(manyDiamonds)).isNegative();
            assertThat(new Money(coins, new BigDecimal("2")).compareTo(oneCoin)).isPositive();
        }
    }

    @Nested
    @DisplayName("an id")
    final class Ids {

        @Test
        @DisplayName("is lowercase letters, digits and hyphens, and nothing else")
        void readsWhatLooksLikeAnId() {
            assertThat(CurrencyId.parse("  Coins ")).contains(coins);
            assertThat(CurrencyId.parse("plot coins")).isEmpty();
            assertThat(CurrencyId.parse("-coins")).isEmpty();
            assertThat(CurrencyId.parse("")).isEmpty();
        }
    }
}
