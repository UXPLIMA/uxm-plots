package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Renting a plot for a while.
 *
 * <p>The case this slice exists for is at the bottom: what happens when the time runs out. The answer has
 * to be "the right to build stops and nothing else changes", and it has to be worked out from the clock,
 * because a server that was down over the moment a tenancy ended must come back with it ended and a server
 * that swept a flag would come back with it still running.
 */
final class RentPlotTest {

    private static final PlotId PLOT = new PlotId("creative", new PlotCoordinates(0, 0));
    private static final Instant WHEN = Instant.parse("2026-09-22T12:00:00Z");
    private static final Money PRICE = new Money(new CurrencyId("diamonds"), BigDecimal.valueOf(40));
    private static final Duration WEEK = Duration.ofDays(7);

    private final FakePlotRepository plots = new FakePlotRepository();
    private final FakeRentRepository rents = new FakeRentRepository();

    private final UUID owner = UUID.randomUUID();
    private final UUID tenant = UUID.randomUUID();

    private RentPlot at(Instant now) {
        return new RentPlot(plots, rents, Clock.fixed(now, ZoneOffset.UTC));
    }

    private Plot claimed() {
        Plot plot = Plot.claimedBy(PLOT, owner, WHEN);
        plots.save(plot);
        return plot;
    }

    private void offered() {
        claimed();
        at(WHEN).offer(owner, PLOT, PRICE, WEEK);
    }

    @Test
    @DisplayName("a merged build is let whole: offered from one square, rented from another, built on everywhere")
    void aMergeIsLetWhole() {
        PlotId member = new PlotId("creative", new PlotCoordinates(1, 0));
        claimed();
        plots.merge(member, PLOT);

        at(WHEN).offer(owner, member, PRICE, WEEK);
        at(WHEN).rent(tenant, PLOT, price -> true);

        assertThat(at(WHEN).isRentedBy(tenant, PLOT)).isTrue();
        assertThat(at(WHEN).isRentedBy(tenant, member))
                .describedAs("the protection asks by the square a block is on, and every square is the build")
                .isTrue();
        assertThat(at(WHEN).rent(UUID.randomUUID(), member, price -> true))
                .describedAs("and the other square is not a second letting of the same build")
                .isInstanceOf(RentPlot.Outcome.AlreadyLet.class);
    }

    @Nested
    @DisplayName("the sign")
    final class Sign {

        @Test
        @DisplayName("goes up at the terms the owner asked")
        void up() {
            claimed();

            assertThat(at(WHEN).offer(owner, PLOT, PRICE, WEEK)).isInstanceOf(RentPlot.Outcome.Offered.class);
            assertThat(at(WHEN).termsOf(PLOT)).map(offer -> offer.period()).contains(WEEK);
        }

        @Test
        @DisplayName("comes down without ending anybody's time")
        void down() {
            offered();
            at(WHEN).rent(tenant, PLOT, price -> true);

            at(WHEN).withdraw(owner, PLOT);

            assertThat(at(WHEN).termsOf(PLOT)).isEmpty();
            assertThat(at(WHEN.plus(Duration.ofDays(1))).isRentedBy(tenant, PLOT))
                    .describedAs("they paid for a week and the owner taking the sign down is not a refund")
                    .isTrue();
        }

        @Test
        @DisplayName("is the owner's alone")
        void ownerOnly() {
            claimed();

            assertThat(at(WHEN).offer(tenant, PLOT, PRICE, WEEK)).isInstanceOf(RentPlot.Outcome.NotTheOwner.class);
        }
    }

    @Nested
    @DisplayName("taking one")
    final class Taking {

        @Test
        @DisplayName("grants building until the period is up")
        void grants() {
            offered();

            assertThat(at(WHEN).rent(tenant, PLOT, price -> true)).isInstanceOf(RentPlot.Outcome.Renting.class);
            assertThat(at(WHEN.plus(Duration.ofDays(6))).isRentedBy(tenant, PLOT))
                    .isTrue();
        }

        @Test
        @DisplayName("never moves who owns the plot")
        void ownershipStays() {
            offered();

            at(WHEN).rent(tenant, PLOT, price -> true);

            // The whole reason a rent running out is safe: nothing was moved, so there is nothing to undo.
            assertThat(plots.find(PLOT).orElseThrow().owner()).isEqualTo(owner);
        }

        @Test
        @DisplayName("refuses while somebody else's time is still running")
        void alreadyLet() {
            offered();
            at(WHEN).rent(tenant, PLOT, price -> true);

            assertThat(at(WHEN.plus(Duration.ofDays(1))).rent(UUID.randomUUID(), PLOT, price -> true))
                    .isInstanceOf(RentPlot.Outcome.AlreadyLet.class);
        }

        @Test
        @DisplayName("lets somebody else in once it has run out")
        void afterwards() {
            offered();
            at(WHEN).rent(tenant, PLOT, price -> true);

            assertThat(at(WHEN.plus(Duration.ofDays(8))).rent(UUID.randomUUID(), PLOT, price -> true))
                    .isInstanceOf(RentPlot.Outcome.Renting.class);
        }

        @Test
        @DisplayName("refuses the owner, who builds here anyway")
        void theirOwn() {
            offered();

            assertThat(at(WHEN).rent(owner, PLOT, price -> true)).isEqualTo(new RentPlot.Outcome.TheirOwn(PLOT));
        }

        @Test
        @DisplayName("asks for the money only once every refusal has passed")
        void refusalsFirst() {
            List<Money> asked = new ArrayList<>();
            offered();

            at(WHEN).rent(owner, PLOT, price -> asked.add(price));

            assertThat(asked).isEmpty();
        }

        @Test
        @DisplayName("writes nothing when the money did not move")
        void unpaid() {
            offered();

            assertThat(at(WHEN).rent(tenant, PLOT, price -> false)).isEqualTo(new RentPlot.Outcome.CannotAfford(PRICE));
            assertThat(at(WHEN).isRentedBy(tenant, PLOT)).isFalse();
            assertThat(rents.tenancyCount()).isZero();
        }
    }

    @Nested
    @DisplayName("renewing")
    final class Renewing {

        @Test
        @DisplayName("adds a period to the end when they renew early")
        void early() {
            offered();
            at(WHEN).rent(tenant, PLOT, price -> true);

            at(WHEN.plus(Duration.ofDays(3))).rent(tenant, PLOT, price -> true);

            // They paid for a week, renewed on day three, and have eleven days left rather than seven.
            assertThat(at(WHEN.plus(Duration.ofDays(13))).isRentedBy(tenant, PLOT))
                    .isTrue();
            assertThat(at(WHEN.plus(Duration.ofDays(15))).isRentedBy(tenant, PLOT))
                    .isFalse();
        }

        @Test
        @DisplayName("adds a period to today when they come back after it ran out")
        void late() {
            offered();
            at(WHEN).rent(tenant, PLOT, price -> true);

            Instant fortnight = WHEN.plus(Duration.ofDays(14));
            at(fortnight).rent(tenant, PLOT, price -> true);

            // A period from today rather than one that started a week ago and is already gone.
            assertThat(at(fortnight.plus(Duration.ofDays(6))).isRentedBy(tenant, PLOT))
                    .isTrue();
        }

        @Test
        @DisplayName("keeps one row and the day they first moved in")
        void oneRow() {
            offered();
            at(WHEN).rent(tenant, PLOT, price -> true);

            at(WHEN.plus(Duration.ofDays(3))).rent(tenant, PLOT, price -> true);

            assertThat(rents.tenancyCount()).isEqualTo(1);
            assertThat(rents.tenancyOn(PLOT).orElseThrow().from()).isEqualTo(WHEN);
        }
    }

    @Nested
    @DisplayName("when the time runs out")
    final class RunsOut {

        @Test
        @DisplayName("the right to build stops, worked out from the clock")
        void buildingStops() {
            offered();
            at(WHEN).rent(tenant, PLOT, price -> true);

            assertThat(at(WHEN.plus(Duration.ofDays(7)).minusSeconds(1)).isRentedBy(tenant, PLOT))
                    .isTrue();
            assertThat(at(WHEN.plus(Duration.ofDays(7))).isRentedBy(tenant, PLOT))
                    .describedAs("nothing was called to make this happen. It is a comparison.")
                    .isFalse();
        }

        @Test
        @DisplayName("the plot, its owner and the row are all exactly as they were")
        void nothingElseChanges() {
            offered();
            at(WHEN).rent(tenant, PLOT, price -> true);
            Plot before = plots.find(PLOT).orElseThrow();

            RentPlot afterwards = at(WHEN.plus(Duration.ofDays(30)));
            afterwards.isRentedBy(tenant, PLOT);
            afterwards.running(tenant);

            assertThat(plots.find(PLOT)).contains(before);
            assertThat(rents.tenancyCount())
                    .describedAs("the row is kept, so a tenant who comes back is offered a renewal rather"
                            + " than a fresh start")
                    .isEqualTo(1);
        }

        @Test
        @DisplayName("they are no longer renting anything")
        void notRentingAnyMore() {
            offered();
            at(WHEN).rent(tenant, PLOT, price -> true);

            assertThat(at(WHEN.plus(Duration.ofDays(1))).running(tenant)).hasSize(1);
            assertThat(at(WHEN.plus(Duration.ofDays(8))).running(tenant)).isEmpty();
        }
    }

    /**
     * A tenancy is the landlord's to give, so it ends when the plot stops being theirs.
     *
     * <p>Nothing asked. The row named the owner who let the plot and the clock was the only thing read, so a
     * plot sold, or given back and claimed by somebody else, still had its old tenant building on it: on a
     * build the new owner never let to anybody, for a price paid to somebody else.
     */
    @Nested
    @DisplayName("when the plot changes hands")
    final class ChangingHands {

        private final UUID buyer = UUID.randomUUID();
        private final UUID stranger = UUID.randomUUID();

        private void letAndSold() {
            offered();
            at(WHEN).rent(tenant, PLOT, price -> true);
            plots.save(Plot.claimedBy(PLOT, buyer, WHEN.plus(Duration.ofDays(1))));
        }

        @Test
        @DisplayName("the old tenant may no longer build")
        void theTenantIsOut() {
            letAndSold();

            assertThat(at(WHEN.plus(Duration.ofDays(2))).isRentedBy(tenant, PLOT))
                    .describedAs("the buyer let the plot to nobody")
                    .isFalse();
            assertThat(at(WHEN.plus(Duration.ofDays(2))).running(tenant)).isEmpty();
            assertThat(at(WHEN.plus(Duration.ofDays(2))).runningOn(PLOT)).isEmpty();
        }

        @Test
        @DisplayName("the new owner's own terms let it to somebody else")
        void theNewOwnerLetsItAgain() {
            letAndSold();
            at(WHEN.plus(Duration.ofDays(2))).offer(buyer, PLOT, PRICE, WEEK);

            assertThat(at(WHEN.plus(Duration.ofDays(2))).rent(stranger, PLOT, price -> true))
                    .describedAs("the old tenancy is the old owner's, and it holds nothing against the new one")
                    .isInstanceOf(RentPlot.Outcome.Renting.class);
            assertThat(at(WHEN.plus(Duration.ofDays(2))).isRentedBy(stranger, PLOT))
                    .isTrue();
        }
    }
}
