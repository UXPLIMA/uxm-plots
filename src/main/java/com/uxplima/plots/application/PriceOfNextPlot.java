package com.uxplima.plots.application;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.world.PlotPrice;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;

/**
 * What the next plot in a world would cost this player.
 *
 * <p>Asked in three places and answered once: before a claim, on the panel that shows somebody what they
 * would pay, and on a refund. Three copies of a curve is three chances for the number somebody is shown to
 * disagree with the number they are charged, and that disagreement is the only kind of money bug a player
 * never forgives.
 *
 * <p>Counted in the world being claimed in and nowhere else. A player's forty plots in a beginners' world
 * must not make their first plot in a builders' world expensive: the two are two files, and neither knows
 * about the other.
 */
@NullMarked
public final class PriceOfNextPlot {

    /** What it would cost, and whether this server can take it. */
    @NullMarked
    public sealed interface Answer {

        /** It costs nothing here. */
        record Free() implements Answer {}

        /** This much, in this currency, which is ready. */
        record Costs(Money amount, Currency currency) implements Answer {}

        /** There is no such plot world. */
        record NoSuchWorld(String world) implements Answer {}

        /**
         * The world prices in money this server cannot take.
         *
         * <p>Named separately from {@code Free} on purpose. A world that charges in a currency nobody can
         * pay must refuse the claim rather than hand the plot over for nothing: an operator who installs
         * Vault a week later would find a hundred plots given away.
         */
        record CannotBePaid(CurrencyId wanted) implements Answer {}
    }

    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final Currencies currencies;

    public PriceOfNextPlot(PlotRepository plots, PlotWorlds worlds, Currencies currencies) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.currencies = Objects.requireNonNull(currencies, "currencies");
    }

    /** What the next plot costs. */
    public Answer forNextPlot(UUID player, String world) {
        return priced(player, world, (price, owned) -> price.forNumber(owned));
    }

    /**
     * What giving one back hands over.
     *
     * <p>A world that charges nothing refunds nothing, and so does one whose share is zero, which is the
     * shipped default: a refund is a decision an operator makes rather than one this plugin makes for them.
     */
    public Answer forRefund(UUID player, String world) {
        return priced(player, world, (price, owned) -> owned < 1 ? BigDecimal.ZERO : price.refundFor(owned));
    }

    /** One shape for both, because they differ in one line and share four refusals. */
    private Answer priced(
            UUID player, String world, java.util.function.BiFunction<PlotPrice, Integer, BigDecimal> how) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(world, "world");

        Optional<PlotWorldSpec> spec = worlds.find(world);
        if (spec.isEmpty()) {
            return new Answer.NoSuchWorld(world);
        }
        PlotPrice price = spec.get().price();
        if (price.isFree()) {
            return new Answer.Free();
        }
        // A world that names a currency gets that one or nothing. Falling back to the preferred currency
        // when a named one is missing would charge in money the operator did not choose, which is worse
        // than refusing: they would find out from a player's complaint rather than from the console.
        Optional<Currency> currency = price.currencyId().map(currencies::find).orElseGet(currencies::preferred);
        if (currency.isEmpty() || !currency.get().isReady()) {
            return new Answer.CannotBePaid(price.currencyId().orElse(new CurrencyId("none")));
        }
        BigDecimal amount = how.apply(price, plots.countIn(player, world));
        if (amount.signum() == 0) {
            return new Answer.Free();
        }
        return new Answer.Costs(new Money(currency.get().id(), amount), currency.get());
    }
}
