package com.uxplima.plots.application;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.TipRepository;
import com.uxplima.plots.application.port.Wallets;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * A visitor paying the person who built what they are standing in.
 *
 * <p>Two movements and they are not the same movement. The money is taken from the visitor and given to the
 * owner, and the tip is written against the plot. If the take fails nothing else happens; if the give fails
 * the take is put back, because a visitor who paid for nothing is the one outcome worse than a tip that did
 * not go through.
 *
 * <p>Nobody tips themselves, and neither does anybody trusted to build there. A tip is a stranger saying the
 * build was worth something; an owner tipping their own plot is an owner moving money from one pocket to the
 * other to climb a leaderboard.
 *
 * <p>Whether the currency can reach an absent owner is asked before anything moves. An item and experience
 * live inside a player, so a builder who is asleep cannot be paid in them, and telling the visitor that
 * before taking their diamonds is the whole of what makes this trustworthy.
 */
@NullMarked
public final class TipBuilder {

    /**
     * What the operator has decided about tipping.
     *
     * @param least the smallest tip worth the two writes it costs
     * @param most the largest, which is what stops a mistyped number moving somebody's savings
     */
    public record Rules(BigDecimal least, BigDecimal most) {

        public Rules {
            Objects.requireNonNull(least, "least");
            Objects.requireNonNull(most, "most");
            if (least.signum() <= 0) {
                throw new IllegalArgumentException("tips.least has to be more than nothing, got " + least);
            }
            if (most.compareTo(least) < 0) {
                throw new IllegalArgumentException("tips.most cannot be under tips.least");
            }
        }
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** The builder has the money and the plot has the tip. */
        record Tipped(Plot plot, Money amount) implements Outcome {}

        /** Nobody owns this plot, so there is nobody to pay. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** The player tipping builds here, so they would be paying themselves. */
        record NotAVisitor(Plot plot) implements Outcome {}

        /** The file declares no currency by that name. */
        record NoSuchCurrency(String named) implements Outcome {}

        /** It is declared and its plugin is not here. */
        record NotReady(Currency currency) implements Outcome {}

        /** That currency counts in whole numbers and this amount is not one. */
        record NotWhole(Currency currency) implements Outcome {}

        /** Outside what the operator allows, and these are the two ends. */
        record OutOfRange(BigDecimal least, BigDecimal most) implements Outcome {}

        /** The visitor does not have it. */
        record NotEnough(Money held) implements Outcome {}

        /** The owner is away and this currency cannot reach them. */
        record OwnerAway(Currency currency) implements Outcome {}

        /** The take worked and the give did not, so the take was put back. */
        record PutBack(Money amount) implements Outcome {}

        /**
         * The take worked, the give did not, and putting it back failed as well.
         *
         * <p>The visitor is owed the money and nothing in the plugin holds it. Said apart from {@link PutBack},
         * because that one tells the visitor their money is back, and here it is not.
         */
        record Stuck(UUID visitor, PlotId plot, Money amount) implements Outcome {}

        /** Nothing refuses and nothing has moved yet. Never said to a player: it is what the money waits on. */
        record Ready(Plot plot, Currency currency, Money amount) implements Outcome {}
    }

    private final PlotRepository plots;
    private final TipRepository tips;
    private final Currencies currencies;
    private final Supplier<Rules> rules;

    /** Where the money moves: never here, because two players may be two regions. */
    private final Wallets wallets;

    public TipBuilder(
            PlotRepository plots, TipRepository tips, Currencies currencies, Supplier<Rules> rules, Wallets wallets) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.tips = Objects.requireNonNull(tips, "tips");
        this.currencies = Objects.requireNonNull(currencies, "currencies");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.wallets = Objects.requireNonNull(wallets, "wallets");
    }

    /**
     * Pay the builder.
     *
     * @param named which currency, or blank for the one the file puts first
     * @param online whether the owner is reachable right now, which only the caller can know
     * @param then what came of it, which may be said a tick later on another thread
     */
    public void run(UUID visitor, PlotId id, BigDecimal amount, String named, boolean online, Consumer<Outcome> then) {
        Objects.requireNonNull(then, "then");
        Outcome refused = refusal(visitor, id, amount, named, online);
        if (!(refused instanceof Outcome.Ready ready)) {
            then.accept(refused);
            return;
        }
        Money money = ready.amount();
        Currency currency = ready.currency();
        wallets.take(visitor, currency, money, taken -> {
            if (!Boolean.TRUE.equals(taken)) {
                wallets.balance(visitor, currency, held -> then.accept(new Outcome.NotEnough(held)));
                return;
            }
            wallets.give(ready.plot().owner(), currency, money, given -> {
                if (!Boolean.TRUE.equals(given)) {
                    // Put back, and said as what the wallet answers. This used to say put back whatever the
                    // answer was, on the word that a second failure was the wallet's to report, and the
                    // wallet reports nothing: the visitor was told their money was back while it was gone,
                    // and nobody who could repay it heard a thing.
                    wallets.give(
                            visitor,
                            currency,
                            money,
                            back -> then.accept(
                                    Boolean.TRUE.equals(back)
                                            ? new Outcome.PutBack(money)
                                            : new Outcome.Stuck(
                                                    visitor, ready.plot().id(), money)));
                    return;
                }
                // On the build, which is what a merged build's tips are read from, whichever square paid.
                tips.add(ready.plot().id(), money);
                then.accept(new Outcome.Tipped(ready.plot(), money));
            });
        });
    }

    /** Everything that is asked before any money moves, or {@link Outcome.Ready} when nothing refuses. */
    private Outcome refusal(UUID visitor, PlotId id, BigDecimal amount, String named, boolean online) {
        Objects.requireNonNull(visitor, "visitor");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(named, "named");

        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        if (plot.isOwner(visitor) || plot.isMember(visitor)) {
            return new Outcome.NotAVisitor(plot);
        }
        Optional<Currency> found = currencyFor(named);
        if (found.isEmpty()) {
            return new Outcome.NoSuchCurrency(named);
        }
        Currency currency = found.get();
        if (!currency.isReady()) {
            return new Outcome.NotReady(currency);
        }
        Rules current = rules.get();
        if (amount.compareTo(current.least()) < 0 || amount.compareTo(current.most()) > 0) {
            return new Outcome.OutOfRange(current.least(), current.most());
        }
        Money money = new Money(currency.id(), amount);
        if (currency.isWhole() && !money.isWhole()) {
            return new Outcome.NotWhole(currency);
        }
        if (!online && !currency.paysOffline()) {
            // Asked before anything moves. A visitor whose diamonds were taken and whose builder could not
            // be reached would be paying for nothing, and that is the failure nobody forgives.
            return new Outcome.OwnerAway(currency);
        }
        return new Outcome.Ready(plot, currency, money);
    }

    /** The currency somebody named, or the one the file puts first when they named none. */
    private Optional<Currency> currencyFor(String named) {
        if (named.isBlank()) {
            return currencies.preferred();
        }
        return com.uxplima.plots.domain.CurrencyId.parse(named).flatMap(currencies::find);
    }
}
