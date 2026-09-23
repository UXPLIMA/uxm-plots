package com.uxplima.plots.adapter.inbound.command;

import java.math.BigDecimal;
import java.util.List;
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

/**
 * Putting a plot on the market and taking one off it.
 *
 * <p>The buyer pays and the seller is paid, in that order, and the plot moves only once both have happened.
 * A seller who is offline is still paid, if the money can reach them: whether it can is the currency's own
 * question, and a currency that lives inside a player cannot reach one who is asleep. That case refuses the
 * sale rather than taking the buyer's money, because a sale nobody was paid for is a plot taken off
 * somebody for nothing.
 */
@NullMarked
public final class PlotSales {

    private final SellPlot selling;
    private final Currencies currencies;
    private final PlayerDirectory names;
    private final Messages messages;
    private final Server server;
    private final Scheduler scheduler;
    /**
     * Told what was sold, to whom and for how much.
     *
     * <p>A seam rather than the sender, for the same reason everything else here is one: a sale has
     * nothing to do with whether anybody is listening on Discord.
     */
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

    /** Put a sign up at a price somebody typed. */
    public void list(Player seller, PlotId plot, String written, String currencyName) {
        Optional<Money> price = priceOf(seller, written, currencyName);
        if (price.isEmpty()) {
            return;
        }
        said(seller, selling.list(seller.getUniqueId(), plot, price.get()));
    }

    /** Take the sign down. */
    public void unlist(Player seller, PlotId plot) {
        said(seller, selling.unlist(seller.getUniqueId(), plot));
    }

    /** Read what is on the market. */
    public void market(Player asking) {
        List<ForSale> open = selling.onTheMarket();
        messages.send(asking, Keys.PLOT_SALE_HEADER);
        if (open.isEmpty()) {
            messages.send(asking, Keys.PLOT_SALE_NONE);
            return;
        }
        for (ForSale sale : open) {
            messages.send(
                    asking,
                    Keys.PLOT_SALE_LINE,
                    Text.placeholder("plot", sale.plot().toString()),
                    Text.placeholder("owner", names.of(sale.seller())),
                    Text.placeholder("price", ReadableMoney.of(sale.price(), messages, asking)));
        }
    }

    /**
     * Buy the plot somebody is standing on.
     *
     * <p>The buyer is charged, the seller is paid, and only then does the plot move. A seller who cannot be
     * paid stops the sale before the buyer is charged, so nobody is ever out of pocket for a plot they did
     * not get.
     */
    public void buy(Player buyer, PlotId plot) {
        Optional<ForSale> sale = selling.priceOf(plot);
        if (sale.isEmpty()) {
            messages.send(buyer, Keys.PLOT_SALE_NOT_FOR_SALE);
            return;
        }
        Money price = sale.get().price();
        Currency currency = currencies.find(price.currency()).orElse(null);
        if (currency == null || !currency.isReady()) {
            // The plot is for sale. What is wrong is the server, and a buyer told the sign is down walks
            // away while the one person who could fix it hears the wrong complaint.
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
            // The seller cannot be reached and the money lives inside a player. Refused before anything is
            // taken: a sale nobody was paid for is a plot taken off somebody for nothing.
            //
            // Told as what it is. This one comes back by itself when the seller logs in, so a buyer who
            // reads it waits, and a buyer told the plot is not for sale never looks at the sign again.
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

    /**
     * Pay the seller, move the plot, and tell them both.
     *
     * <p>The seller is paid first and the plot moves only if they were. Nothing here touches a wallet
     * directly: {@link Payments} picks the lane from the currency, because money that lives inside a
     * player can only be moved by the region ticking them and money that lives in a database must not be
     * moved from a region at all.
     */
    private void handOver(Player buyer, PlotId plot, UUID seller, Currency currency, Money price) {
        Payments payments = new Payments(scheduler);
        payments.payMaybeAway(seller, server, currency, price, sellerPaid -> {
            if (!sellerPaid) {
                // The seller could not be paid, so the plot does not move and the buyer gets their money
                // back. Handed straight back rather than remembered as owed: a second ledger of what the
                // plugin owes people is the one that goes wrong.
                logger.warn("event=sale_seller_unpaid plot={} seller={}", plot, seller);
                payments.pay(buyer, currency, price, given -> {
                    if (!given) {
                        // Told to the buyer as stuck, and until now to nobody who could put it right.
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
            if (!(outcome instanceof SellPlot.Outcome.Sold)) {
                // The plot did not move after all, which a sign taken down a second earlier can do. Both
                // of them are put back where they were, and putting the seller back means taking the
                // money off them: this line used to pay them, so a sale that fell through made the buyer
                // whole and paid the seller twice, out of nothing.
                undo(buyer, seller, currency, price, payments, plot);
                return;
            }
            announcing.accept(java.util.Map.of(
                    "plot", plot.toString(),
                    "seller", names.of(seller),
                    "buyer", buyer.getName(),
                    "price", price.toString()));
            tellTheSeller(buyer, seller, price);
        });
    }

    /**
     * Put both of them back where they were, and say so when one of them cannot be.
     *
     * <p>The buyer is made whole first and always. Nobody is ever out of pocket for a plot they did not
     * get, and that is worth more than the arithmetic: a player who paid for nothing tells everybody, and
     * a server that is a price short tells one operator once.
     *
     * <p>Then the seller's money comes back off them, which can fail. They may have spent it, or be away
     * with a currency that lives inside them. <b>Nothing here remembers that they owe it.</b> A second
     * ledger of who owes what is the one that disagrees with the first, so it is written down for the
     * operator with everything they need to put it right by hand, and that is all.
     */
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

    /** Tell the seller their plot has gone, if they are here to be told. */
    private void tellTheSeller(Player buyer, UUID seller, Money price) {
        // The roster belongs to the global region, so it is read there rather than on the async lane this
        // is called from. The sale is already written: this is only telling somebody about it.
        scheduler.global(() -> {
            Player watching = server.getPlayer(seller);
            if (watching != null) {
                messages.send(
                        watching,
                        Keys.PLOT_SALE_SOLD,
                        Text.placeholder("player", buyer.getName()),
                        Text.placeholder("price", ReadableMoney.of(price, messages, watching)));
            }
        });
    }

    /** A price somebody typed, or nothing when it is not one. */
    private Optional<Money> priceOf(Player seller, String written, String currencyName) {
        BigDecimal amount;
        try {
            amount = new BigDecimal(written.trim());
        } catch (NumberFormatException notANumber) {
            messages.send(seller, Keys.PLOT_SALE_PRICE_UNREADABLE);
            return Optional.empty();
        }
        // Nothing written means the server's own money, the first it orders, the way every price in a file
        // reads. It said "This server has no money called ." with nothing after "called".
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

    /** What came of it. */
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
