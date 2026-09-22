package com.uxplima.plots.domain.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import com.uxplima.plots.domain.CurrencyId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * What a plot costs, and what the next one costs.
 *
 * <p>Requirement sixty nine: a claim price may climb, and the second plot costs more than the first by a
 * curve the world writes. The curve is the one lever an operator has against hoarding, so the cases below
 * are about the shape being the shape they asked for. The refund case is the one that loses money if it
 * is wrong: a refund worked out at the wrong point on the curve hands back more than the player ever paid.
 *
 * <p><b>And a curve that falls is refused.</b> That is the same clause read the other way and it is one
 * word away from the shipped file: {@code step = 0.0} ships beside {@code curve = "flat"}, so an operator
 * who charges a hundred and changes the one word has written a world whose second plot and every plot
 * after it is free. The price block looks filled in and the first claim is charged.
 */
final class PlotPriceTest {

    private final CurrencyId coins = new CurrencyId("coins");

    @Nested
    @DisplayName("the curve")
    final class Curves {

        @Test
        @DisplayName("is flat when every plot costs the same")
        void staysFlat() {
            PlotPrice price = priced("100", "0", PlotPrice.Curve.FLAT, "0");

            assertThat(price.forNumber(0)).isEqualByComparingTo("100");
            assertThat(price.forNumber(9)).isEqualByComparingTo("100");
        }

        @Test
        @DisplayName("climbs by a fixed amount when it is linear")
        void climbsByAStep() {
            PlotPrice price = priced("100", "50", PlotPrice.Curve.LINEAR, "0");

            assertThat(price.forNumber(0)).isEqualByComparingTo("100");
            assertThat(price.forNumber(1)).isEqualByComparingTo("150");
            assertThat(price.forNumber(4)).isEqualByComparingTo("300");
        }

        @Test
        @DisplayName("multiplies when it is geometric, which is the shape that stops hoarding")
        void multiplies() {
            PlotPrice price = priced("100", "2", PlotPrice.Curve.GEOMETRIC, "0");

            assertThat(price.forNumber(0)).isEqualByComparingTo("100");
            assertThat(price.forNumber(1)).isEqualByComparingTo("200");
            // The eleventh plot costs a thousand times the first, which is the whole argument for the shape.
            assertThat(price.forNumber(10)).isEqualByComparingTo("102400");
        }

        @Test
        @DisplayName("is named in a world file the same way it is named here")
        void readsItsOwnName() {
            for (PlotPrice.Curve shape : PlotPrice.Curve.values()) {
                assertThat(PlotPrice.Curve.parse(shape.name().toLowerCase(java.util.Locale.ROOT)))
                        .contains(shape);
            }
            assertThat(PlotPrice.Curve.parse("exponentialish")).isEmpty();
        }
    }

    @Nested
    @DisplayName("the refund")
    final class Refunds {

        @Test
        @DisplayName("is worked out at the price of the plot being handed back, not the next one")
        void refundsWhatTheyPaid() {
            PlotPrice price = priced("100", "50", PlotPrice.Curve.LINEAR, "1");

            // They hold five. The fifth cost the price at four, which is 300. A refund worked out at five
            // would hand back 350, which is more than they ever paid.
            assertThat(price.refundFor(5)).isEqualByComparingTo("300");
            assertThat(price.forNumber(5)).isEqualByComparingTo("350");
        }

        @Test
        @DisplayName("is a share, so half of what they paid is half whatever that was")
        void givesBackAShare() {
            PlotPrice price = priced("100", "50", PlotPrice.Curve.LINEAR, "0.5");

            assertThat(price.refundFor(1)).isEqualByComparingTo("50");
            assertThat(price.refundFor(5)).isEqualByComparingTo("150");
        }

        @Test
        @DisplayName("is nothing when the operator asked for nothing, which is what ships")
        void refundsNothingByDefault() {
            assertThat(priced("100", "50", PlotPrice.Curve.LINEAR, "0").refundFor(3))
                    .isEqualByComparingTo("0");
        }

        @Test
        @DisplayName("refuses to be worked out for somebody holding none")
        void refusesToRefundNothing() {
            assertThatThrownBy(
                            () -> priced("100", "0", PlotPrice.Curve.FLAT, "1").refundFor(0))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("a world with no price block")
    final class Free {

        @Test
        @DisplayName("charges nothing, which is what every world was before this")
        void chargesNothing() {
            assertThat(PlotPrice.FREE.isFree()).isTrue();
            assertThat(PlotPrice.FREE.forNumber(40)).isEqualByComparingTo("0");
            assertThat(PlotPrice.FREE.currencyId()).isEmpty();
        }
    }

    @Nested
    @DisplayName("a price an operator got wrong")
    final class Wrong {

        @Test
        @DisplayName("refuses a share outside nought to one, which would pay out more than was taken")
        void refusesAShareOverOne() {
            assertThatThrownBy(() -> priced("100", "0", PlotPrice.Curve.FLAT, "1.5"))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> priced("100", "0", PlotPrice.Curve.FLAT, "-0.5"))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("refuses a plot that costs less than nothing")
        void refusesANegativePrice() {
            assertThatThrownBy(() -> priced("-1", "0", PlotPrice.Curve.FLAT, "0"))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("refuses a geometric curve that would give every plot after the first away")
        void refusesAGeometricStepUnderOne() {
            // The one edit. Shipped step of zero, curve changed to the word that stops hoarding, and the
            // world hands out everything after the first claim.
            assertThatThrownBy(() -> priced("100", "0", PlotPrice.Curve.GEOMETRIC, "0"))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> priced("100", "0.5", PlotPrice.Curve.GEOMETRIC, "0"))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("allows a geometric step of exactly one, which is flat and charges every time")
        void allowsAStepOfOne() {
            PlotPrice price = priced("100", "1", PlotPrice.Curve.GEOMETRIC, "0");

            assertThat(price.forNumber(0)).isEqualByComparingTo("100");
            assertThat(price.forNumber(9)).isEqualByComparingTo("100");
        }

        @Test
        @DisplayName("leaves a free world alone, because a shape that gives nothing away is only a word")
        void leavesAFreeWorldAlone() {
            PlotPrice free = priced("0", "0", PlotPrice.Curve.GEOMETRIC, "0");

            assertThat(free.isFree()).isTrue();
            assertThat(free.forNumber(3)).isEqualByComparingTo("0");
        }

        @Test
        @DisplayName("only geometric can fall, because the other two cannot be stepped below themselves")
        void onlygeometricFalls() {
            assertThat(PlotPrice.Curve.GEOMETRIC.fallsWith(new BigDecimal("0.99")))
                    .isTrue();
            assertThat(PlotPrice.Curve.GEOMETRIC.fallsWith(BigDecimal.ONE)).isFalse();
            assertThat(PlotPrice.Curve.LINEAR.fallsWith(BigDecimal.ZERO)).isFalse();
            assertThat(PlotPrice.Curve.FLAT.fallsWith(BigDecimal.ZERO)).isFalse();
        }
    }

    private PlotPrice priced(String first, String step, PlotPrice.Curve curve, String refund) {
        return new PlotPrice(new BigDecimal(first), new BigDecimal(step), curve, coins, new BigDecimal(refund));
    }
}
