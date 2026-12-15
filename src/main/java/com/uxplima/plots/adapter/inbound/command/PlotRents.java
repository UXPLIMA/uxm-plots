package com.uxplima.plots.adapter.inbound.command;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.Payments;
import com.uxplima.plots.adapter.outbound.ReadableDates;
import com.uxplima.plots.adapter.outbound.ReadableLengths;
import com.uxplima.plots.adapter.outbound.ReadableMoney;
import com.uxplima.plots.application.RentPlot;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForRent;
import com.uxplima.plots.domain.sale.Tenancy;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

@NullMarked
public final class PlotRents {

    private static final Duration ONE_DAY = Duration.ofDays(1);

    private final RentPlot renting;
    private final Currencies currencies;
    private final Messages messages;
    private final Server server;
    private final Scheduler scheduler;

    private final java.util.function.Function<PlotId, String> titles;

    private final Logger logger;

    public PlotRents(
            RentPlot renting,
            Currencies currencies,
            Messages messages,
            Server server,
            Scheduler scheduler,
            java.util.function.Function<PlotId, String> titles,
            Logger logger) {
        this.renting = Objects.requireNonNull(renting, "renting");
        this.currencies = Objects.requireNonNull(currencies, "currencies");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.server = Objects.requireNonNull(server, "server");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.titles = Objects.requireNonNull(titles, "titles");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void offer(Player owner, PlotId plot, String price, String currencyName, String days) {
        boolean periodInTheMiddle = days.isBlank()
                && !currencyName.isBlank()
                && currencyName.chars().allMatch(Character::isDigit);
        String currency = periodInTheMiddle ? "" : currencyName;
        String period = periodInTheMiddle ? currencyName : days;
        Optional<Money> asking = priceOf(owner, price, currency);
        if (asking.isEmpty()) {
            return;
        }
        Optional<Duration> lasting = periodOf(owner, period);
        if (lasting.isEmpty()) {
            return;
        }
        said(owner, renting.offer(owner.getUniqueId(), plot, asking.get(), lasting.get()));
    }

    public void withdraw(Player owner, PlotId plot) {
        said(owner, renting.withdraw(owner.getUniqueId(), plot));
    }

    public List<ForRent> onOffer() {
        return renting.onOffer();
    }

    public void mine(Player asking) {
        List<Tenancy> held = renting.running(asking.getUniqueId());
        messages.send(asking, Keys.PLOT_RENT_MINE_HEADER);
        if (held.isEmpty()) {
            messages.send(asking, Keys.PLOT_RENT_MINE_NONE);
            return;
        }
        for (Tenancy tenancy : held) {
            messages.send(
                    asking,
                    Keys.PLOT_RENT_MINE_LINE,
                    Text.placeholder("plot", titles.apply(tenancy.plot())),
                    Text.placeholder(
                            "left", ReadableLengths.of(tenancy.leftAt(java.time.Instant.now()), messages, asking)));
        }
    }

    public void take(Player tenant, PlotId plot) {
        Optional<ForRent> offer = renting.termsOf(plot);
        if (offer.isEmpty()) {
            messages.send(tenant, Keys.PLOT_RENT_NOT_FOR_RENT);
            return;
        }
        Money price = offer.get().price();
        Currency currency = currencies.find(price.currency()).orElse(null);
        if (currency == null || !currency.isReady()) {
            messages.send(
                    tenant,
                    Keys.PLOT_RENT_NOT_READY,
                    Text.placeholder("currency", ReadableMoney.name(price.currency(), messages, tenant)));
            logger.warn(
                    "event=rent_currency_missing plot={} currency={}",
                    plot,
                    price.currency().id());
            return;
        }
        UUID owner = offer.get().owner();
        Payments payments = new Payments(scheduler);
        payments.charge(tenant, currency, price, taken -> {
            if (!taken) {
                messages.send(
                        tenant,
                        Keys.PLOT_RENT_NOT_ENOUGH,
                        Text.placeholder("price", ReadableMoney.of(price, messages, tenant)));
                return;
            }
            payTheOwner(tenant, plot, owner, currency, price, payments);
        });
    }

    private void payTheOwner(
            Player tenant, PlotId plot, UUID owner, Currency currency, Money price, Payments payments) {
        payments.payMaybeAway(owner, server, currency, price, ownerPaid -> {
            if (!ownerPaid) {
                logger.warn("event=rent_owner_unpaid plot={} owner={}", plot, owner);
                payments.pay(tenant, currency, price, given -> {
                    if (!given) {
                        logger.warn(
                                "event=rent_refund_failed plot={} tenant={} price={}",
                                plot,
                                tenant.getUniqueId(),
                                price);
                    }
                    messages.send(
                            tenant,
                            given ? Keys.PLOT_RENT_OWNER_UNPAID : Keys.PLOT_RENT_STUCK,
                            Text.placeholder("price", ReadableMoney.of(price, messages, tenant)));
                });
                return;
            }
            RentPlot.Outcome outcome = renting.rent(tenant.getUniqueId(), plot, asked -> true);
            said(tenant, outcome);
            if (!(outcome instanceof RentPlot.Outcome.Renting)) {
                undo(tenant, owner, currency, price, payments, plot);
            }
        });
    }

    private void undo(Player tenant, UUID owner, Currency currency, Money price, Payments payments, PlotId plot) {
        payments.pay(tenant, currency, price, back -> {
            if (!Boolean.TRUE.equals(back)) {
                logger.warn("event=rent_refund_failed plot={} tenant={} price={}", plot, tenant.getUniqueId(), price);
            }
        });
        payments.chargeMaybeAway(owner, server, currency, price, taken -> {
            if (!Boolean.TRUE.equals(taken)) {
                logger.warn("event=rent_unwind_failed plot={} owner={} price={}", plot, owner, price);
            }
        });
    }

    private Optional<Money> priceOf(Player owner, String written, String currencyName) {
        BigDecimal amount;
        try {
            amount = new BigDecimal(written.trim());
        } catch (NumberFormatException notANumber) {
            messages.send(owner, Keys.PLOT_SALE_PRICE_UNREADABLE);
            return Optional.empty();
        }
        if (currencyName.isBlank() && currencies.preferred().isEmpty()) {
            messages.send(owner, Keys.PLOT_SALE_NO_CURRENCY);
            return Optional.empty();
        }
        Optional<CurrencyId> currency = currencyName.isBlank()
                ? currencies.preferred().map(com.uxplima.plots.application.port.Currency::id)
                : CurrencyId.parse(currencyName);
        if (currency.isEmpty() || currencies.find(currency.get()).isEmpty()) {
            messages.send(owner, Keys.PLOT_SALE_NO_SUCH_CURRENCY, Text.placeholder("input", currencyName));
            return Optional.empty();
        }
        if (amount.signum() <= 0) {
            messages.send(owner, Keys.PLOT_SALE_PRICE_UNREADABLE);
            return Optional.empty();
        }
        return Optional.of(new Money(currency.get(), amount));
    }

    private Optional<Duration> periodOf(Player owner, String written) {
        try {
            long days = Long.parseLong(written.trim());
            if (days < 1) {
                messages.send(owner, Keys.PLOT_RENT_PERIOD_UNREADABLE);
                return Optional.empty();
            }
            return Optional.of(ONE_DAY.multipliedBy(days));
        } catch (NumberFormatException notANumber) {
            messages.send(owner, Keys.PLOT_RENT_PERIOD_UNREADABLE);
            return Optional.empty();
        }
    }

    private void said(Player player, RentPlot.Outcome outcome) {
        switch (outcome) {
            case RentPlot.Outcome.Offered offered ->
                messages.send(
                        player,
                        Keys.PLOT_RENT_OFFERED,
                        Text.placeholder(
                                "price", ReadableMoney.of(offered.offer().price(), messages, player)),
                        Text.placeholder(
                                "period", ReadableLengths.of(offered.offer().period(), messages, player)));
            case RentPlot.Outcome.Withdrawn down -> messages.send(player, Keys.PLOT_RENT_WITHDRAWN);
            case RentPlot.Outcome.Renting taken ->
                messages.send(
                        player,
                        taken.renewed() ? Keys.PLOT_RENT_RENEWED : Keys.PLOT_RENT_TAKEN,
                        Text.placeholder("plot", titles.apply(taken.tenancy().plot())),
                        Text.placeholder(
                                "left",
                                ReadableLengths.of(taken.tenancy().leftAt(java.time.Instant.now()), messages, player)));
            case RentPlot.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case RentPlot.Outcome.NotTheOwner theirs -> messages.send(player, Keys.PLOT_OWNER_ONLY);
            case RentPlot.Outcome.NotForRent none -> messages.send(player, Keys.PLOT_RENT_NOT_FOR_RENT);
            case RentPlot.Outcome.TheirOwn own -> messages.send(player, Keys.PLOT_RENT_YOUR_OWN);
            case RentPlot.Outcome.AlreadyLet let ->
                messages.send(
                        player,
                        Keys.PLOT_RENT_ALREADY_LET,
                        Text.placeholder(
                                "until",
                                ReadableDates.moment(
                                        let.tenancy().until(),
                                        messages.localeOf(player),
                                        java.time.ZoneId.systemDefault())));
            case RentPlot.Outcome.CannotAfford poor ->
                messages.send(
                        player,
                        Keys.PLOT_RENT_NOT_ENOUGH,
                        Text.placeholder("price", ReadableMoney.of(poor.price(), messages, player)));
        }
    }
}
