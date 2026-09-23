package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.Wallets;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * A visitor paying the person who built what they are standing in.
 *
 * <p>Requirement seventy two: a visitor tips the builder from inside the plot, the total is shown on the
 * plot, and it has its own leaderboard. This is the tipping. What the plot then says is next door in
 * {@code PlotWordsTest}, and the board is held by {@code EveryBoardReachesEveryPlaceTest}.
 *
 * <p><b>Visitor is the word that does the work.</b> An owner tipping their own plot, or somebody trusted
 * to build on it, is money going from one pocket to the other to climb a leaderboard, and the board is
 * the only reason anybody would.
 *
 * <p>Every other case below is about money not moving when it should not, because that is the only half
 * of this a player will ever complain about. A tip that fails costs nothing; a tip that takes and does
 * not arrive costs a server its reputation, and the two are one line apart in the code.
 */
final class TipBuilderTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");

    private final UUID owner = UUID.randomUUID();
    private final UUID member = UUID.randomUUID();
    private final UUID visitor = UUID.randomUUID();
    private final PlotId id = PlotId.of("creative", 1, 2);

    private final FakePlotRepository plots = new FakePlotRepository();
    private final FakeTipRepository tips = new FakeTipRepository();
    private final FakeCurrency coins = new FakeCurrency("coins");
    private final FakeCurrency diamonds = new FakeCurrency("diamonds");

    private TipBuilder.Rules rules = new TipBuilder.Rules(BigDecimal.ONE, new BigDecimal("1000"));

    /**
     * The wallets, moving money at once and on this thread. The order the tip moves money in is the tip's
     * own and is what these cases hold; which lane each movement happens on is {@code Payments}' question.
     */
    private static final Wallets AT_ONCE = new Wallets() {
        @Override
        public void take(UUID who, Currency currency, Money amount, Consumer<Boolean> then) {
            then.accept(currency.take(who, amount));
        }

        @Override
        public void give(UUID who, Currency currency, Money amount, Consumer<Boolean> then) {
            then.accept(currency.give(who, amount));
        }

        @Override
        public void balance(UUID who, Currency currency, Consumer<Money> then) {
            then.accept(currency.balanceOf(who));
        }
    };

    private final TipBuilder builder =
            new TipBuilder(plots, tips, new FakeCurrencies(coins, diamonds), () -> rules, AT_ONCE);

    /** The tip, asked and answered in one call, which is what every case below reads. */
    private final Tipping tip = new Tipping();

    private final class Tipping {

        TipBuilder.Outcome run(UUID who, PlotId plot, BigDecimal amount, String named, boolean online) {
            java.util.concurrent.atomic.AtomicReference<TipBuilder.Outcome> said =
                    new java.util.concurrent.atomic.AtomicReference<>();
            builder.run(who, plot, amount, named, online, said::set);
            return java.util.Objects.requireNonNull(said.get(), "the tip answered nothing");
        }
    }

    @Test
    @DisplayName("a tip paid on any square of a merged build is added to the build's own total")
    void aMergeIsTippedOnItsRoot() {
        PlotId member = PlotId.of("creative", 2, 2);
        plots.given(Plot.claimedBy(id, owner, NOW));
        plots.merge(member, id);
        coins.given(visitor, "100");

        tip.run(visitor, member, new BigDecimal("25"), "", true);

        assertThat(tips.of(id))
                .describedAs("read off the root, as the level and the board read it")
                .hasSize(1);
        assertThat(tips.of(member)).isEmpty();
    }

    @Nested
    @DisplayName("a tip that goes through")
    final class Paid {

        @Test
        @DisplayName("moves the money and writes it against the plot")
        void movesTheMoney() {
            plots.given(Plot.claimedBy(id, owner, NOW));
            coins.given(visitor, "100");

            TipBuilder.Outcome outcome = tip.run(visitor, id, new BigDecimal("25"), "", true);

            assertThat(outcome).isInstanceOf(TipBuilder.Outcome.Tipped.class);
            assertThat(coins.balanceText(visitor)).isEqualTo("75");
            assertThat(coins.balanceText(owner)).isEqualTo("25");
            assertThat(tips.of(id)).containsExactly(new Money(coins.id(), new BigDecimal("25")));
        }

        @Test
        @DisplayName("uses the currency somebody named rather than the first one")
        void usesTheNamedCurrency() {
            plots.given(Plot.claimedBy(id, owner, NOW));
            diamonds.given(visitor, "5");

            tip.run(visitor, id, new BigDecimal("3"), "diamonds", true);

            assertThat(diamonds.balanceText(owner)).isEqualTo("3");
            assertThat(coins.balanceText(owner)).isEqualTo("0");
        }

        @Test
        @DisplayName("adds to what the plot already holds in that currency")
        void addsToTheTotal() {
            plots.given(Plot.claimedBy(id, owner, NOW));
            coins.given(visitor, "100");

            tip.run(visitor, id, new BigDecimal("10"), "", true);
            tip.run(visitor, id, new BigDecimal("15"), "", true);

            assertThat(tips.of(id)).containsExactly(new Money(coins.id(), new BigDecimal("25")));
        }
    }

    @Nested
    @DisplayName("a tip that does not")
    final class Refused {

        @Test
        @DisplayName("takes nothing when the owner is away and the money cannot reach them")
        void refusesBeforeTakingAnything() {
            plots.given(Plot.claimedBy(id, owner, NOW));
            coins.given(visitor, "100");
            coins.paysOffline = false;

            TipBuilder.Outcome outcome = tip.run(visitor, id, new BigDecimal("25"), "", false);

            assertThat(outcome).isInstanceOf(TipBuilder.Outcome.OwnerAway.class);
            assertThat(coins.balanceText(visitor)).isEqualTo("100");
        }

        @Test
        @DisplayName("puts the money back when the give fails after the take worked")
        void putsItBack() {
            plots.given(Plot.claimedBy(id, owner, NOW));
            coins.given(visitor, "100");
            coins.cannotBePaid = owner;

            TipBuilder.Outcome outcome = tip.run(visitor, id, new BigDecimal("25"), "", true);

            assertThat(outcome).isInstanceOf(TipBuilder.Outcome.PutBack.class);
            assertThat(tips.of(id)).isEmpty();
            // The money, and not only the answer. This case used to say the give failed for the whole
            // currency, which failed the refund too, so deleting the line that puts it back left it
            // green. A tip that takes and does not arrive is the one failure here that costs a server its
            // reputation.
            assertThat(coins.balanceText(visitor))
                    .describedAs("the visitor paid for nothing, so the visitor has their money")
                    .isEqualTo("100");
        }

        @Test
        @DisplayName("says the money is stuck, and not back, when putting it back fails too")
        void saysStuckWhenTheRefundFails() {
            plots.given(Plot.claimedBy(id, owner, NOW));
            coins.given(visitor, "100");
            coins.cannotBePaid = owner;
            coins.cannotBePaidEither = visitor;

            TipBuilder.Outcome outcome = tip.run(visitor, id, new BigDecimal("25"), "", true);

            // This used to answer PutBack whatever the refund said, so the visitor was told their money was
            // back while it was gone. The answer carries who, where and how much, which is what the line an
            // operator repays it from needs.
            assertThat(outcome)
                    .isEqualTo(new TipBuilder.Outcome.Stuck(visitor, id, new Money(coins.id(), new BigDecimal("25"))));
            assertThat(coins.balanceText(visitor)).isEqualTo("75");
            assertThat(tips.of(id)).isEmpty();
        }

        @Test
        @DisplayName("refuses the owner and everybody who builds there")
        void refusesTheOnesWhoBuildThere() {
            plots.given(Plot.claimedBy(id, owner, NOW).withMember(member, Set.of(TrustGrade.BUILD)));
            coins.given(owner, "100");
            coins.given(member, "100");

            assertThat(tip.run(owner, id, BigDecimal.TEN, "", true)).isInstanceOf(TipBuilder.Outcome.NotAVisitor.class);
            assertThat(tip.run(member, id, BigDecimal.TEN, "", true))
                    .isInstanceOf(TipBuilder.Outcome.NotAVisitor.class);
            assertThat(coins.balanceText(owner)).isEqualTo("100");
        }

        @Test
        @DisplayName("refuses a currency this server declares and cannot use")
        void refusesACurrencyThatIsNotReady() {
            plots.given(Plot.claimedBy(id, owner, NOW));
            coins.given(visitor, "100");
            coins.ready = false;

            assertThat(tip.run(visitor, id, BigDecimal.TEN, "", true)).isInstanceOf(TipBuilder.Outcome.NotReady.class);
            assertThat(coins.balanceText(visitor)).isEqualTo("100");
        }

        @Test
        @DisplayName("refuses half a diamond rather than rounding it")
        void refusesAFractionOfAWholeCurrency() {
            plots.given(Plot.claimedBy(id, owner, NOW));
            diamonds.whole = true;
            diamonds.given(visitor, "100");

            assertThat(tip.run(visitor, id, new BigDecimal("2.5"), "diamonds", true))
                    .isInstanceOf(TipBuilder.Outcome.NotWhole.class);
            assertThat(diamonds.balanceText(visitor)).isEqualTo("100");
        }

        @Test
        @DisplayName("refuses a number outside what the operator allows, at both ends")
        void refusesOutsideTheRange() {
            plots.given(Plot.claimedBy(id, owner, NOW));
            coins.given(visitor, "100000");
            rules = new TipBuilder.Rules(new BigDecimal("5"), new BigDecimal("50"));

            assertThat(tip.run(visitor, id, new BigDecimal("1"), "", true))
                    .isInstanceOf(TipBuilder.Outcome.OutOfRange.class);
            assertThat(tip.run(visitor, id, new BigDecimal("500"), "", true))
                    .isInstanceOf(TipBuilder.Outcome.OutOfRange.class);
            assertThat(coins.balanceText(visitor)).isEqualTo("100000");
        }

        @Test
        @DisplayName("says so when this server has no money by that name")
        void refusesAnUnknownCurrency() {
            plots.given(Plot.claimedBy(id, owner, NOW));

            assertThat(tip.run(visitor, id, BigDecimal.TEN, "rubies", true))
                    .isEqualTo(new TipBuilder.Outcome.NoSuchCurrency("rubies"));
        }

        @Test
        @DisplayName("says what the visitor has when they do not have enough")
        void saysWhatTheyHave() {
            plots.given(Plot.claimedBy(id, owner, NOW));
            coins.given(visitor, "3");

            assertThat(tip.run(visitor, id, BigDecimal.TEN, "", true))
                    .isEqualTo(new TipBuilder.Outcome.NotEnough(new Money(coins.id(), new BigDecimal("3"))));
        }

        @Test
        @DisplayName("says so when nobody owns the plot, and nothing moves")
        void refusesAnUnclaimedPlot() {
            coins.given(visitor, "100");

            assertThat(tip.run(visitor, id, BigDecimal.TEN, "", true))
                    .isInstanceOf(TipBuilder.Outcome.NotClaimed.class);
            assertThat(coins.balanceText(visitor)).isEqualTo("100");
        }
    }
}
