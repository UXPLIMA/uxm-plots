package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;
import java.util.function.Function;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import com.uxplima.plots.adapter.inbound.Payments;
import com.uxplima.plots.adapter.outbound.ReadableMoney;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.OwedRewards;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

@NullMarked
public final class OwedRewardsListener implements Listener {

    private final OwedRewards owed;
    private final Currencies currencies;
    private final Payments payments;
    private final Messages messages;
    private final Scheduler scheduler;
    private final Function<String, String> contestNames;
    private final Logger logger;

    public OwedRewardsListener(
            OwedRewards owed,
            Currencies currencies,
            Payments payments,
            Messages messages,
            Scheduler scheduler,
            Function<String, String> contestNames,
            Logger logger) {
        this.logger = Objects.requireNonNull(logger, "logger");
        this.owed = Objects.requireNonNull(owed, "owed");
        this.currencies = Objects.requireNonNull(currencies, "currencies");
        this.payments = Objects.requireNonNull(payments, "payments");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.contestNames = Objects.requireNonNull(contestNames, "contestNames");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        scheduler.async(() -> {
            for (OwedRewards.Owed prize : owed.takeAll(player.getUniqueId())) {
                pay(player, prize);
            }
        });
    }

    private void pay(Player player, OwedRewards.Owed prize) {
        Currency currency = currencies.find(prize.amount().currency()).orElse(null);
        if (currency == null || !currency.isReady()) {
            stillOwed(prize, "currency");
            return;
        }
        payments.pay(player, currency, prize.amount(), paid -> {
            if (!Boolean.TRUE.equals(paid)) {
                owed.owe(prize);
                logger.warn(
                        "event=owed_reward_unpaid contest={} place={} player={} amount={} reason=refused",
                        prize.contest(),
                        prize.place(),
                        prize.player(),
                        prize.amount());
                return;
            }
            messages.send(
                    player,
                    Keys.CONTEST_RESULT_PAID_LATE,
                    Text.placeholder("contest", contestNames.apply(prize.contest())),
                    Text.placeholder("place", String.valueOf(prize.place())),
                    Text.placeholder("amount", ReadableMoney.of(prize.amount(), messages, player)));
        });
    }

    private void stillOwed(OwedRewards.Owed prize, String reason) {
        owed.owe(prize);
        logger.warn(
                "event=owed_reward_unpaid contest={} place={} player={} amount={} reason={}",
                prize.contest(),
                prize.place(),
                prize.player(),
                prize.amount(),
                reason);
    }
}
