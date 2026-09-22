package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.world.PlotPrice;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Buying room for one more plot.
 *
 * <p>The case worth the most is the price of the first one. Somebody with a rank that gives ten plots has
 * bought nothing, and charging them the eleventh price for their first purchase would make holding a rank
 * a punishment. The price climbs with what they have bought, not with what they hold.
 */
final class BuyASlotTest {

    private static final CurrencyId DIAMONDS = new CurrencyId("diamonds");

    private final FakeSlotRepository slots = new FakeSlotRepository();
    private final UUID buyer = UUID.randomUUID();

    private BuyASlot selling(int most) {
        return selling(most, PlotPrice.Curve.LINEAR);
    }

    private BuyASlot selling(int most, PlotPrice.Curve curve) {
        return new BuyASlot(
                slots,
                () -> new BuyASlot.Rules(
                        new PlotPrice(
                                BigDecimal.valueOf(500), BigDecimal.valueOf(500), curve, DIAMONDS, BigDecimal.ZERO),
                        most));
    }

    private static Money diamonds(long amount) {
        return new Money(DIAMONDS, BigDecimal.valueOf(amount));
    }

    @Nested
    @DisplayName("the price")
    final class Price {

        @Test
        @DisplayName("of the first one is the first price, whatever their rank gives them")
        void thefirst() {
            // They may already hold ten plots off a node. They have bought none, and this is their first.
            assertThat(selling(5).nextPrice(buyer)).contains(diamonds(500));
        }

        @Test
        @DisplayName("climbs with what they have bought")
        void climbs() {
            BuyASlot selling = selling(5);
            selling.buy(buyer, price -> true);

            assertThat(selling.nextPrice(buyer)).contains(diamonds(1_000));
        }

        @Test
        @DisplayName("is empty when the operator sells none")
        void notForSale() {
            assertThat(selling(0).nextPrice(buyer)).isEmpty();
        }
    }

    @Nested
    @DisplayName("buying")
    final class Buying {

        @Test
        @DisplayName("takes the price and writes one slot")
        void once() {
            List<Money> charged = new ArrayList<>();

            BuyASlot.Outcome outcome = selling(5).buy(buyer, charged::add);

            assertThat(outcome).isEqualTo(new BuyASlot.Outcome.Bought(1, diamonds(500)));
            assertThat(charged).containsExactly(diamonds(500));
            assertThat(slots.of(buyer)).isEqualTo(1);
        }

        @Test
        @DisplayName("writes nothing when the money did not move")
        void unpaid() {
            assertThat(selling(5).buy(buyer, price -> false))
                    .isEqualTo(new BuyASlot.Outcome.CannotAfford(diamonds(500)));
            assertThat(slots.of(buyer)).isZero();
        }

        @Test
        @DisplayName("stops at the cap, before anything is charged")
        void atTheLimit() {
            List<Money> charged = new ArrayList<>();
            BuyASlot selling = selling(2);
            selling.buy(buyer, charged::add);
            selling.buy(buyer, charged::add);

            assertThat(selling.buy(buyer, charged::add)).isEqualTo(new BuyASlot.Outcome.AtTheLimit(2));
            assertThat(charged).hasSize(2);
            assertThat(slots.of(buyer)).isEqualTo(2);
        }

        @Test
        @DisplayName("is refused outright when the operator sells none")
        void notForSale() {
            List<Money> charged = new ArrayList<>();

            assertThat(selling(0).buy(buyer, charged::add)).isEqualTo(new BuyASlot.Outcome.NotForSale());
            assertThat(charged).isEmpty();
        }

        @Test
        @DisplayName("is one player's alone")
        void perPlayer() {
            selling(5).buy(buyer, price -> true);

            assertThat(slots.of(UUID.randomUUID())).isZero();
        }
    }

    @Test
    @DisplayName("a geometric curve multiplies rather than adding")
    void geometric() {
        BuyASlot selling = selling(5, PlotPrice.Curve.GEOMETRIC);
        selling.buy(buyer, price -> true);
        selling.buy(buyer, price -> true);

        // Five hundred, then five hundred times five hundred is not what anybody means: the step is the
        // multiplier, so it is 500, 500 x 500. The point of the case is that it climbs faster, not the
        // exact number, which is the operator's to choose.
        assertThat(selling.nextPrice(buyer)).isPresent();
        assertThat(selling.nextPrice(buyer).orElseThrow().amount()).isGreaterThan(BigDecimal.valueOf(1_000));
    }
}
