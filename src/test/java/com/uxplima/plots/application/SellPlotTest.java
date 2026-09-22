package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.personality.Kind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Selling a plot to another player.
 *
 * <p>The case this whole slice turns on is the one at the bottom: what a buyer gets. A sale that quietly
 * behaved like an abandon and a claim would hand somebody an empty square with no members, no settings and
 * no history, after they paid for a well known build, and none of it could be put back. The rest of the
 * cases here are the ways money or a plot could go missing between two people.
 */
final class SellPlotTest {

    private static final PlotId PLOT = new PlotId("creative", new PlotCoordinates(0, 0));
    private static final Instant WHEN = Instant.parse("2026-09-22T12:00:00Z");
    private static final Instant LATER = WHEN.plusSeconds(3600);
    private static final Money PRICE = new Money(new CurrencyId("diamonds"), BigDecimal.valueOf(250));

    private final FakePlotRepository plots = new FakePlotRepository();
    private final FakeSaleRepository sales = new FakeSaleRepository();
    private final FakePlotLimits limits = new FakePlotLimits(0, 0);

    private final UUID seller = UUID.randomUUID();
    private final UUID buyer = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final UUID banned = UUID.randomUUID();

    /** Whose group was broken up, and which plot, in the order it was asked. */
    private final java.util.List<String> broken = new java.util.ArrayList<>();

    private final SellPlot selling = new SellPlot(
            plots, sales, limits, Clock.fixed(LATER, ZoneOffset.UTC), (owner, id) -> broken.add(owner + "/" + id));

    private Plot claimed() {
        Plot plot = Plot.claimedBy(PLOT, seller, WHEN);
        plots.save(plot);
        return plot;
    }

    @Nested
    @DisplayName("the sign")
    final class Sign {

        @Test
        @DisplayName("goes up at the price the owner asked")
        void up() {
            claimed();

            assertThat(selling.list(seller, PLOT, PRICE)).isInstanceOf(SellPlot.Outcome.Listed.class);
            assertThat(selling.priceOf(PLOT)).map(sale -> sale.price()).contains(PRICE);
        }

        @Test
        @DisplayName("comes down again")
        void down() {
            claimed();
            selling.list(seller, PLOT, PRICE);

            assertThat(selling.unlist(seller, PLOT)).isEqualTo(new SellPlot.Outcome.Unlisted(PLOT));
            assertThat(selling.priceOf(PLOT)).isEmpty();
        }

        @Test
        @DisplayName("is the owner's alone, not a trusted member's")
        void ownerOnly() {
            Plot plot = claimed();
            plots.save(plot.withMember(friend, Set.of(TrustGrade.SETTINGS)));

            // Somebody allowed to change a plot's flags is not somebody allowed to sell it out from under
            // the person who owns it.
            assertThat(selling.list(friend, PLOT, PRICE)).isInstanceOf(SellPlot.Outcome.NotTheOwner.class);
            assertThat(sales.size()).isZero();
        }

        @Test
        @DisplayName("stops counting once the plot has changed hands another way")
        void expiresOnATransfer() {
            Plot plot = claimed();
            selling.list(seller, PLOT, PRICE);

            // Staff moved it, or the seller abandoned and somebody else claimed it. The sign was the old
            // owner's word, and paying the money to whoever holds it now would pay it to the buyer.
            plots.save(plot.ownedBy(UUID.randomUUID(), LATER));

            assertThat(selling.priceOf(PLOT)).isEmpty();
            assertThat(selling.onTheMarket()).isEmpty();
        }
    }

    @Nested
    @DisplayName("the refusals")
    final class Refusals {

        @Test
        @DisplayName("nothing that is not for sale")
        void notForSale() {
            claimed();

            assertThat(selling.buy(buyer, PLOT, price -> true)).isEqualTo(new SellPlot.Outcome.NotForSale(PLOT));
        }

        @Test
        @DisplayName("nobody buying their own plot")
        void theirOwn() {
            claimed();
            selling.list(seller, PLOT, PRICE);

            assertThat(selling.buy(seller, PLOT, price -> true)).isEqualTo(new SellPlot.Outcome.TheirOwn(PLOT));
        }

        @Test
        @DisplayName("nobody who already holds as many plots as they may")
        void atTheirLimit() {
            claimed();
            selling.list(seller, PLOT, PRICE);
            limits.total = 1;
            plots.save(Plot.claimedBy(new PlotId("creative", new PlotCoordinates(9, 9)), buyer, WHEN));

            assertThat(selling.buy(buyer, PLOT, price -> true)).isEqualTo(new SellPlot.Outcome.AtTheirLimit(1));
        }

        @Test
        @DisplayName("happen before the money is asked for")
        void beforeAnyMoney() {
            List<Money> asked = new ArrayList<>();
            claimed();
            selling.list(seller, PLOT, PRICE);

            selling.buy(seller, PLOT, price -> asked.add(price));

            assertThat(asked)
                    .describedAs("a buyer told no must have had nothing taken")
                    .isEmpty();
        }

        @Test
        @DisplayName("leave the plot and the sign exactly as they were when the money did not move")
        void unpaid() {
            claimed();
            selling.list(seller, PLOT, PRICE);

            assertThat(selling.buy(buyer, PLOT, price -> false)).isEqualTo(new SellPlot.Outcome.CannotAfford(PRICE));
            assertThat(plots.find(PLOT).orElseThrow().owner()).isEqualTo(seller);
            assertThat(selling.priceOf(PLOT)).isPresent();
            assertThat(broken)
                    .describedAs("a sale that did not happen breaks no group")
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("what the buyer gets")
    final class WhatTheyGet {

        @Test
        @DisplayName("is the plot with everything on it")
        void everything() {
            Plot plot = claimed()
                    .renamedTo(PlotName.of("Sky Castle", 32))
                    .withMember(friend, Set.of(TrustGrade.BUILD))
                    .withBan(banned)
                    .withPersonality(com.uxplima.plots.domain.personality.Personality.PLAIN.with(Kind.MUSIC, "cat"));
            plots.save(plot);
            selling.list(seller, PLOT, PRICE);

            assertThat(selling.buy(buyer, PLOT, price -> true)).isInstanceOf(SellPlot.Outcome.Sold.class);

            Plot sold = plots.find(PLOT).orElseThrow();
            assertThat(sold.owner()).isEqualTo(buyer);
            assertThat(sold.displayName()).map(PlotName::value).contains("Sky Castle");
            assertThat(sold.may(friend, TrustGrade.BUILD))
                    .describedAs("the people who were building on it are still building on it")
                    .isTrue();
            assertThat(sold.isBanned(banned))
                    .describedAs("and the people who were kept out are still kept out")
                    .isTrue();
            assertThat(sold.personality().chosenMusic())
                    .describedAs("and it still sounds like itself")
                    .contains("cat");
        }

        @Test
        @DisplayName("comes with the sign already down")
        void signDown() {
            claimed();
            selling.list(seller, PLOT, PRICE);

            selling.buy(buyer, PLOT, price -> true);

            // The sign is what a second buyer would find. Left up, the plot would be sold twice.
            assertThat(selling.priceOf(PLOT)).isEmpty();
            assertThat(sales.size()).isZero();
        }

        @Test
        @DisplayName("leaves the seller with nothing on it")
        void thesellerKeepsNothing() {
            claimed();
            selling.list(seller, PLOT, PRICE);

            selling.buy(buyer, PLOT, price -> true);

            Plot sold = plots.find(PLOT).orElseThrow();
            assertThat(sold.isOwner(seller)).isFalse();
            assertThat(sold.may(seller, TrustGrade.BUILD)).isFalse();
        }
    }

    /**
     * A plot sold out of a merge leaves it.
     *
     * <p>A merge answers every question about a member with its root's plot. A plot sold out of a group went
     * on answering as the seller's root, so the buyer stood on land they had paid for and read the seller's
     * name, flags and trust list on it. A plot given back already left its group first, and this is the same.
     */
    @Nested
    @DisplayName("a merged plot")
    final class Merged {

        @Test
        @DisplayName("leaves its group before it changes hands, and as the seller's")
        void leavesItsGroup() {
            claimed();
            selling.list(seller, PLOT, PRICE);

            selling.buy(buyer, PLOT, price -> true);

            assertThat(broken).containsExactly(seller + "/" + PLOT);
            assertThat(plots.find(PLOT).orElseThrow().owner()).isEqualTo(buyer);
        }
    }
}
