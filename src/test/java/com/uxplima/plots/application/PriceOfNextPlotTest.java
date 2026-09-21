package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotPrice;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * What the next plot costs this player in this world.
 *
 * <p>The answer has to be the same number the charge takes, which is why it is one use case and not a
 * curve copied into three places. The cases below are the two that would quietly give plots away: a world
 * that prices in money this server cannot take, and a count taken across the wrong world.
 */
final class PriceOfNextPlotTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");

    private final UUID player = UUID.randomUUID();
    private final CurrencyId coins = new CurrencyId("coins");

    private final FakePlotRepository plots = new FakePlotRepository();
    private final FakePlotWorlds worlds = new FakePlotWorlds();
    private final FakeCurrency money = new FakeCurrency("coins");

    private PriceOfNextPlot prices() {
        return new PriceOfNextPlot(plots, worlds, new FakeCurrencies(money));
    }

    @Nested
    @DisplayName("the next plot")
    final class Next {

        @Test
        @DisplayName("costs nothing in a world with no price block")
        void isFreeWhereNothingIsPriced() {
            worlds.given(Worlds.of("creative"));

            assertThat(prices().forNextPlot(player, "creative")).isInstanceOf(PriceOfNextPlot.Answer.Free.class);
        }

        @Test
        @DisplayName("climbs with what the player already holds in that world")
        void climbsWithWhatTheyHold() {
            worlds.given(priced("creative", "100", "50", PlotPrice.Curve.LINEAR));
            plots.given(Plot.claimedBy(PlotId.of("creative", 1, 1), player, NOW));
            plots.given(Plot.claimedBy(PlotId.of("creative", 2, 2), player, NOW));

            PriceOfNextPlot.Answer answer = prices().forNextPlot(player, "creative");

            assertThat(answer)
                    .asInstanceOf(
                            org.assertj.core.api.InstanceOfAssertFactories.type(PriceOfNextPlot.Answer.Costs.class))
                    .satisfies(costs -> assertThat(costs.amount().amount()).isEqualByComparingTo("200"));
        }

        @Test
        @DisplayName("counts the plots of that world alone, so two worlds never price each other")
        void countsOneWorld() {
            worlds.given(priced("creative", "100", "50", PlotPrice.Curve.LINEAR));
            worlds.given(priced("builders", "100", "50", PlotPrice.Curve.LINEAR));
            for (int index = 0; index < 5; index++) {
                plots.given(Plot.claimedBy(PlotId.of("creative", index, 0), player, NOW));
            }

            PriceOfNextPlot.Answer answer = prices().forNextPlot(player, "builders");

            assertThat(answer)
                    .asInstanceOf(
                            org.assertj.core.api.InstanceOfAssertFactories.type(PriceOfNextPlot.Answer.Costs.class))
                    .satisfies(costs -> assertThat(costs.amount().amount()).isEqualByComparingTo("100"));
        }

        @Test
        @DisplayName("refuses rather than giving the plot away when the money cannot be taken")
        void refusesMoneyThisServerCannotTake() {
            worlds.given(priced("creative", "100", "0", PlotPrice.Curve.FLAT));
            money.ready = false;

            assertThat(prices().forNextPlot(player, "creative"))
                    .isInstanceOf(PriceOfNextPlot.Answer.CannotBePaid.class);
        }

        @Test
        @DisplayName("says so when the world is not a plot world")
        void refusesAnUnknownWorld() {
            assertThat(prices().forNextPlot(player, "nowhere"))
                    .isEqualTo(new PriceOfNextPlot.Answer.NoSuchWorld("nowhere"));
        }
    }

    @Nested
    @DisplayName("the refund")
    final class Refund {

        @Test
        @DisplayName("is the price of the plot being handed back")
        void refundsWhatTheyPaid() {
            worlds.given(refunding("creative", "100", "50", "1"));
            for (int index = 0; index < 5; index++) {
                plots.given(Plot.claimedBy(PlotId.of("creative", index, 0), player, NOW));
            }

            PriceOfNextPlot.Answer answer = prices().forRefund(player, "creative");

            assertThat(answer)
                    .asInstanceOf(
                            org.assertj.core.api.InstanceOfAssertFactories.type(PriceOfNextPlot.Answer.Costs.class))
                    .satisfies(costs -> assertThat(costs.amount().amount()).isEqualByComparingTo("300"));
        }

        @Test
        @DisplayName("is nothing when the world refunds nothing, which is what ships")
        void refundsNothingByDefault() {
            worlds.given(priced("creative", "100", "50", PlotPrice.Curve.LINEAR));
            plots.given(Plot.claimedBy(PlotId.of("creative", 1, 1), player, NOW));

            assertThat(prices().forRefund(player, "creative")).isInstanceOf(PriceOfNextPlot.Answer.Free.class);
        }

        @Test
        @DisplayName("is nothing to somebody holding none, rather than throwing at them")
        void refundsNothingToSomebodyWithNone() {
            worlds.given(refunding("creative", "100", "50", "1"));

            assertThat(prices().forRefund(player, "creative")).isInstanceOf(PriceOfNextPlot.Answer.Free.class);
        }
    }

    private PlotWorldSpec priced(String world, String first, String step, PlotPrice.Curve curve) {
        return Worlds.priced(
                world, new PlotPrice(new BigDecimal(first), new BigDecimal(step), curve, coins, BigDecimal.ZERO));
    }

    private PlotWorldSpec refunding(String world, String first, String step, String share) {
        return Worlds.priced(
                world,
                new PlotPrice(
                        new BigDecimal(first),
                        new BigDecimal(step),
                        PlotPrice.Curve.LINEAR,
                        coins,
                        new BigDecimal(share)));
    }
}
