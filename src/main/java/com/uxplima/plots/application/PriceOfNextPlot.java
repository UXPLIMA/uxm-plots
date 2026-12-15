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

@NullMarked
public final class PriceOfNextPlot {

    @NullMarked
    public sealed interface Answer {

        record Free() implements Answer {}

        record Costs(Money amount, Currency currency) implements Answer {}

        record NoSuchWorld(String world) implements Answer {}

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

    public Answer forNextPlot(UUID player, String world) {
        return priced(player, world, (price, owned) -> price.forNumber(owned));
    }

    public Answer forRefund(UUID player, String world) {
        return priced(player, world, (price, owned) -> owned < 1 ? BigDecimal.ZERO : price.refundFor(owned));
    }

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
