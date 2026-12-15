package com.uxplima.plots.adapter.inbound.command;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.Payments;
import com.uxplima.plots.adapter.outbound.ReadableMoney;
import com.uxplima.plots.application.SellPlot;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForSale;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

@NullMarked
public final class PlotSales {

    private final SellPlot selling;
    private final Currencies currencies;
    private final PlayerDirectory names;
    private final Messages messages;
    private final Server server;
    private final Scheduler scheduler;
    private final java.util.function.Consumer<java.util.Map<String, String>> announcing;

    private final Logger logger;

    public PlotSales(
            SellPlot selling,
            Currencies currencies,
            PlayerDirectory names,
            Messages messages,
            Server server,
            Scheduler scheduler,
            java.util.function.Consumer<java.util.Map<String, String>> announcing,
            Logger logger) {
        this.selling = Objects.requireNonNull(selling, "selling");
        this.currencies = Objects.requireNonNull(currencies, "currencies");
        this.names = Objects.requireNonNull(names, "names");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.server = Objects.requireNonNull(server, "server");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.announcing = Objects.requireNonNull(announcing, "announcing");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void list(Player seller, PlotId plot, String written, String currencyName) {
        Optional<Money> price = priceOf(seller, written, currencyName);
        if (price.isEmpty()) {
            return;
        }
        said(seller, selling.list(seller.getUniqueId(), plot, price.get()));
    }

    public void unlist(Player seller, PlotId plot) {
        said(seller, selling.unlist(seller.getUniqueId(), plot));
    }

    public java.util.List<ForSale> onTheMarket() {
        return selling.onTheMarket();
    }

    public void buy(Player buyer, PlotId plot) {
        Optional<ForSale> sale = selling.priceOf(plot);
        if (sale.isEmpty()) {
            messages.send(buyer, Keys.PLOT_SALE_NOT_FOR_SALE);
            return;
        }
        Money price = sale.get().price();
        Currency currency = currencies.find(price.currency()).orElse(null);
        if (currency == null || !currency.isReady()) {
            messages.send(
                    buyer,
                    Keys.PLOT_SALE_NOT_READY,
                    Text.placeholder("currency", ReadableMoney.name(price.currency(), messages, buyer)));
            logger.warn(
                    "event=sale_currency_missing plot={} currency={}",
                    plot,
                    price.currency().id());
            return;
        }
        UUID seller = sale.get().seller();
        if (!currency.paysOffline() && server.getPlayer(seller) == null) {
            messages.send(
                    buyer,
                    Keys.PLOT_SALE_SELLER_AWAY,
                    Text.placeholder("currency", ReadableMoney.name(currency.id(), messages, buyer)));
            return;
        }
        new Payments(scheduler).charge(buyer, currency, price, taken -> {
            if (!taken) {
                messages.send(
                        buyer,
                        Keys.PLOT_SALE_NOT_ENOUGH,
                        Text.placeholder("price", ReadableMoney.of(price, messages, buyer)));
                return;
            }
            handOver(buyer, plot, seller, currency, price);
        });
    }

    private void handOver(Player buyer, PlotId plot, UUID seller, Currency currency, Money price) {
        Payments payments = new Payments(scheduler);
        payments.payMaybeAway(seller, server, currency, price, sellerPaid -> {
            if (!sellerPaid) {
                logger.warn("event=sale_seller_unpaid plot={} seller={}", plot, seller);
                payments.pay(buyer, currency, price, given -> {
                    if (!given) {
                        logger.warn(
                                "event=sale_refund_failed plot={} buyer={} price={}", plot, buyer.getUniqueId(), price);
                    }
                    messages.send(
                            buyer,
                            given ? Keys.PLOT_SALE_SELLER_UNPAID : Keys.PLOT_SALE_STUCK,
                            Text.placeholder("price", ReadableMoney.of(price, messages, buyer)));
                });
                return;
            }
            SellPlot.Outcome outcome = selling.buy(buyer.getUniqueId(), plot, paid -> true);
            said(buyer, outcome);
            if (!(outcome instanceof SellPlot.Outcome.Sold sold)) {
                undo(buyer, seller, currency, price, payments, plot);
                return;
            }
            announcing.accept(java.util.Map.of(
                    "plot", plot.toString(),
                    "seller", names.of(seller),
                    "buyer", buyer.getName(),
                    "price", price.toString()));
            tellTheSeller(buyer, seller, price, soldAs(sold));
        });
    }

    private void undo(Player buyer, UUID seller, Currency currency, Money price, Payments payments, PlotId plot) {
        payments.pay(buyer, currency, price, back -> {
            if (!Boolean.TRUE.equals(back)) {
                logger.warn("event=sale_refund_failed plot={} buyer={} price={}", plot, buyer.getUniqueId(), price);
            }
        });
        payments.chargeMaybeAway(seller, server, currency, price, taken -> {
            if (!Boolean.TRUE.equals(taken)) {
                logger.warn("event=sale_unwind_failed plot={} seller={} price={}", plot, seller, price);
            }
        });
    }

    private String soldAs(SellPlot.Outcome.Sold sold) {
        return sold.plot()
                .displayName()
                .map(com.uxplima.plots.domain.PlotName::value)
                .orElseGet(() -> names.of(sold.seller()));
    }

    private void tellTheSeller(Player buyer, UUID seller, Money price, String plotWord) {
        scheduler.global(() -> {
            Player watching = server.getPlayer(seller);
            if (watching != null) {
                messages.send(
                        watching,
                        Keys.PLOT_SALE_SOLD,
                        Text.placeholder("player", buyer.getName()),
                        Text.placeholder("plot", plotWord),
                        Text.placeholder("price", ReadableMoney.of(price, messages, watching)));
            }
        });
    }

    private Optional<Money> priceOf(Player seller, String written, String currencyName) {
        BigDecimal amount;
        try {
            amount = new BigDecimal(written.trim());
        } catch (NumberFormatException notANumber) {
            messages.send(seller, Keys.PLOT_SALE_PRICE_UNREADABLE);
            return Optional.empty();
        }
        if (currencyName.isBlank() && currencies.preferred().isEmpty()) {
            messages.send(seller, Keys.PLOT_SALE_NO_CURRENCY);
            return Optional.empty();
        }
        Optional<CurrencyId> currency = currencyName.isBlank()
                ? currencies.preferred().map(com.uxplima.plots.application.port.Currency::id)
                : CurrencyId.parse(currencyName);
        if (currency.isEmpty() || currencies.find(currency.get()).isEmpty()) {
            messages.send(seller, Keys.PLOT_SALE_NO_SUCH_CURRENCY, Text.placeholder("input", currencyName));
            return Optional.empty();
        }
        if (amount.signum() <= 0) {
            messages.send(seller, Keys.PLOT_SALE_PRICE_UNREADABLE);
            return Optional.empty();
        }
        return Optional.of(new Money(currency.get(), amount));
    }

    private void said(Player player, SellPlot.Outcome outcome) {
        switch (outcome) {
            case SellPlot.Outcome.Listed listed ->
                messages.send(
                        player,
                        Keys.PLOT_SALE_LISTED,
                        Text.placeholder("price", ReadableMoney.of(listed.sale().price(), messages, player)));
            case SellPlot.Outcome.Unlisted down -> messages.send(player, Keys.PLOT_SALE_UNLISTED);
            case SellPlot.Outcome.Sold sold ->
                messages.send(
                        player,
                        Keys.PLOT_SALE_BOUGHT,
                        Text.placeholder("plot", soldAs(sold)),
                        Text.placeholder("price", ReadableMoney.of(sold.price(), messages, player)));
            case SellPlot.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case SellPlot.Outcome.NotTheOwner theirs -> messages.send(player, Keys.PLOT_OWNER_ONLY);
            case SellPlot.Outcome.NotForSale none -> messages.send(player, Keys.PLOT_SALE_NOT_FOR_SALE);
            case SellPlot.Outcome.TheirOwn own -> messages.send(player, Keys.PLOT_SALE_YOUR_OWN);
            case SellPlot.Outcome.AtTheirLimit full ->
                messages.send(player, Keys.PLOT_SALE_AT_LIMIT, Text.placeholder("limit", String.valueOf(full.limit())));
            case SellPlot.Outcome.CannotAfford poor ->
                messages.send(
                        player,
                        Keys.PLOT_SALE_NOT_ENOUGH,
                        Text.placeholder("price", ReadableMoney.of(poor.price(), messages, player)));
        }
    }
}
