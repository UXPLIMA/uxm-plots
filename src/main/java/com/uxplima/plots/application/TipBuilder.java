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

@NullMarked
public final class TipBuilder {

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

    @NullMarked
    public sealed interface Outcome {

        record Tipped(Plot plot, Money amount) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotAVisitor(Plot plot) implements Outcome {}

        record NoSuchCurrency(String named) implements Outcome {}

        record NotReady(Currency currency) implements Outcome {}

        record NotWhole(Currency currency) implements Outcome {}

        record OutOfRange(BigDecimal least, BigDecimal most) implements Outcome {}

        record NotEnough(Money held) implements Outcome {}

        record OwnerAway(Currency currency) implements Outcome {}

        record PutBack(Money amount) implements Outcome {}

        record Stuck(UUID visitor, PlotId plot, Money amount) implements Outcome {}

        record Ready(Plot plot, Currency currency, Money amount) implements Outcome {}
    }

    private final PlotRepository plots;
    private final TipRepository tips;
    private final Currencies currencies;
    private final Supplier<Rules> rules;

    private final Wallets wallets;

    public TipBuilder(
            PlotRepository plots, TipRepository tips, Currencies currencies, Supplier<Rules> rules, Wallets wallets) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.tips = Objects.requireNonNull(tips, "tips");
        this.currencies = Objects.requireNonNull(currencies, "currencies");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.wallets = Objects.requireNonNull(wallets, "wallets");
    }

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
                tips.add(ready.plot().id(), money);
                then.accept(new Outcome.Tipped(ready.plot(), money));
            });
        });
    }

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
            return new Outcome.OwnerAway(currency);
        }
        return new Outcome.Ready(plot, currency, money);
    }

    private Optional<Currency> currencyFor(String named) {
        if (named.isBlank()) {
            return currencies.preferred();
        }
        return com.uxplima.plots.domain.CurrencyId.parse(named).flatMap(currencies::find);
    }
}
