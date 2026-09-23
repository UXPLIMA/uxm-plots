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

/**
 * Putting a plot up to rent, taking one, and reading what is on offer.
 *
 * <p>The same ordering as a sale and for the same reason: the owner is paid, and only then does the tenant
 * get the right to build. An owner who cannot be paid stops the letting before the tenant is charged.
 *
 * <p>Nothing here ever takes anything away. A period that runs out stops answering yes to a block event and
 * that is the whole of it: the blocks stay, the plot stays, the row stays.
 */
@NullMarked
public final class PlotRents {

    /** How a period is typed: a number of days, which is what anybody means by renting a plot. */
    private static final Duration ONE_DAY = Duration.ofDays(1);

    private final RentPlot renting;
    private final Currencies currencies;
    private final PlayerDirectory names;
    private final Messages messages;
    private final Server server;
    private final Scheduler scheduler;
    private final Logger logger;

    public PlotRents(
            RentPlot renting,
            Currencies currencies,
            PlayerDirectory names,
            Messages messages,
            Server server,
            Scheduler scheduler,
            Logger logger) {
        this.renting = Objects.requireNonNull(renting, "renting");
        this.currencies = Objects.requireNonNull(currencies, "currencies");
        this.names = Objects.requireNonNull(names, "names");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.server = Objects.requireNonNull(server, "server");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * Put a sign up at a price and a period somebody typed.
     *
     * <p>The currency sits between the two and may be left out, so {@code rent 20 7} arrives with the seven
     * where the currency goes. A currency is a word and a period is a number, so a number there with nothing
     * after it is the period. It was read as a currency called 7.
     */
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

    /** Take the sign down. */
    public void withdraw(Player owner, PlotId plot) {
        said(owner, renting.withdraw(owner.getUniqueId(), plot));
    }

    /** Read what is up to rent. */
    public void market(Player asking) {
        List<ForRent> open = renting.onOffer();
        messages.send(asking, Keys.PLOT_RENT_HEADER);
        if (open.isEmpty()) {
            messages.send(asking, Keys.PLOT_RENT_NONE);
            return;
        }
        for (ForRent offer : open) {
            messages.send(
                    asking,
                    Keys.PLOT_RENT_LINE,
                    Text.placeholder("plot", offer.plot().toString()),
                    Text.placeholder("owner", names.of(offer.owner())),
                    Text.placeholder("price", ReadableMoney.of(offer.price(), messages, asking)),
                    Text.placeholder("period", ReadableLengths.of(offer.period(), messages, asking)));
        }
    }

    /** Read what this player is renting right now. */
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
                    Text.placeholder("plot", tenancy.plot().toString()),
                    Text.placeholder(
                            "left", ReadableLengths.of(tenancy.leftAt(java.time.Instant.now()), messages, asking)));
        }
    }

    /**
     * Take the plot somebody is standing on for a period.
     *
     * <p>The owner is paid first and the tenancy is written only if they were, so nobody is ever out of
     * pocket for a period they did not get.
     */
    public void take(Player tenant, PlotId plot) {
        Optional<ForRent> offer = renting.termsOf(plot);
        if (offer.isEmpty()) {
            messages.send(tenant, Keys.PLOT_RENT_NOT_FOR_RENT);
            return;
        }
        Money price = offer.get().price();
        Currency currency = currencies.find(price.currency()).orElse(null);
        if (currency == null || !currency.isReady()) {
            // The sign is up. What is wrong is the server, and a tenant told the sign is down stops
            // looking at it while the one person who could fix it hears the wrong complaint.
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

    /** Pay the owner, write the tenancy, and hand the rent back when either does not happen. */
    private void payTheOwner(
            Player tenant, PlotId plot, UUID owner, Currency currency, Money price, Payments payments) {
        payments.payMaybeAway(owner, server, currency, price, ownerPaid -> {
            if (!ownerPaid) {
                logger.warn("event=rent_owner_unpaid plot={} owner={}", plot, owner);
                payments.pay(tenant, currency, price, given -> {
                    if (!given) {
                        // Told to the tenant as stuck, and until now to nobody who could put it right.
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
                // The sign came down a second ago, or somebody else took it. Both of them are put back
                // where they were, and putting the owner back means taking the money off them: this line
                // used to pay them, so a tenancy that fell through refunded the tenant and paid the owner
                // twice, out of nothing.
                undo(tenant, owner, currency, price, payments, plot);
            }
        });
    }

    /**
     * Put both of them back where they were, and say so when one of them cannot be.
     *
     * <p>The tenant is made whole first and always. Nobody pays for a period they did not get. Then the
     * owner's money comes back off them, which can fail: they may have spent it, or be away with a
     * currency that lives inside them. Nothing remembers that they owe it, because a second ledger of who
     * owes what is the one that disagrees with the first. It is written down for the operator instead.
     */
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

    /** A price somebody typed, or nothing when it is not one. */
    private Optional<Money> priceOf(Player owner, String written, String currencyName) {
        BigDecimal amount;
        try {
            amount = new BigDecimal(written.trim());
        } catch (NumberFormatException notANumber) {
            messages.send(owner, Keys.PLOT_SALE_PRICE_UNREADABLE);
            return Optional.empty();
        }
        // Nothing written means the server's own money, the first it orders, the way every price in a file
        // reads. It said "This server has no money called ." with nothing after "called".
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

    /** A period somebody typed, in days, or nothing when it is not one. */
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

    /** What came of it. */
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
