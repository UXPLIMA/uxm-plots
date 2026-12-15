package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.adapter.outbound.contest.ContestFiles;
import com.uxplima.plots.adapter.outbound.contest.RewardLadder;
import com.uxplima.plots.application.SettleContest;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.OwedRewards;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.contest.ContestResult;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.Pot;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

@NullMarked
public final class ContestSettlement {

    private final SettleContest settling;
    private final ContestFiles contests;
    private final Function<String, RewardLadder> ladders;
    private final Function<String, Pot> pots;
    private final Currencies currencies;
    private final Payments payments;
    private final Effects effects;
    private final Messages messages;
    private final Server server;
    private final Scheduler scheduler;
    private final BiConsumer<UUID, String> placed;
    private final BiConsumer<ContestSpec, List<ContestResult>> archiving;
    private final java.util.function.Consumer<ContestSpec> ground;

    private final java.util.function.Consumer<ContestSpec> forgetting;

    private final BiConsumer<ContestSpec, ContestResult> announcing;
    private final OwedRewards owed;
    private final Logger logger;

    public ContestSettlement(
            SettleContest settling,
            ContestFiles contests,
            Function<String, RewardLadder> ladders,
            Function<String, Pot> pots,
            Currencies currencies,
            Payments payments,
            Effects effects,
            Messages messages,
            Server server,
            Scheduler scheduler,
            BiConsumer<UUID, String> placed,
            BiConsumer<ContestSpec, List<ContestResult>> archiving,
            java.util.function.Consumer<ContestSpec> ground,
            java.util.function.Consumer<ContestSpec> forgetting,
            BiConsumer<ContestSpec, ContestResult> announcing,
            OwedRewards owed,
            Logger logger) {
        this.owed = Objects.requireNonNull(owed, "owed");
        this.settling = Objects.requireNonNull(settling, "settling");
        this.contests = Objects.requireNonNull(contests, "contests");
        this.ladders = Objects.requireNonNull(ladders, "ladders");
        this.pots = Objects.requireNonNull(pots, "pots");
        this.currencies = Objects.requireNonNull(currencies, "currencies");
        this.payments = Objects.requireNonNull(payments, "payments");
        this.effects = Objects.requireNonNull(effects, "effects");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.server = Objects.requireNonNull(server, "server");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.placed = Objects.requireNonNull(placed, "placed");
        this.archiving = Objects.requireNonNull(archiving, "archiving");
        this.ground = Objects.requireNonNull(ground, "ground");
        this.forgetting = Objects.requireNonNull(forgetting, "forgetting");
        this.announcing = Objects.requireNonNull(announcing, "announcing");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void sweep() {
        for (ContestSpec contest : contests.all()) {
            if (settling.run(contest) instanceof SettleContest.Outcome.Settled settled) {
                step(contest, "archive", () -> archiving.accept(contest, settled.places()));
                step(contest, "announce", () -> announce(contest, settled.places()));
                step(contest, "ladder", () -> pay(contest, settled.places()));
                step(contest, "ground", () -> ground.accept(contest));
                step(contest, "forget", () -> forgetting.accept(contest));
            }
        }
    }

    private void step(ContestSpec contest, String what, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException failed) {
            logger.warn("event=settlement_step_failed contest={} step={}", contest.id(), what, failed);
        }
    }

    private void announce(ContestSpec contest, List<ContestResult> places) {
        for (ContestResult result : places) {
            if (!result.isWinner()) {
                continue;
            }
            String who = nameOf(result);
            announcing.accept(contest, result);
            for (UUID winner : result.paid()) {
                placed.accept(winner, String.valueOf(result.place()));
            }
            scheduler.global(() -> {
                for (Player watching : server.getOnlinePlayers()) {
                    messages.send(
                            watching,
                            Keys.CONTEST_RESULT_ANNOUNCED,
                            Text.placeholder("contest", contest.name()),
                            Text.placeholder("who", who));
                }
            });
        }
    }

    private void pay(ContestSpec contest, List<ContestResult> places) {
        RewardLadder ladder = ladders.apply(contest.id());
        Pot pot = pots.apply(contest.id());
        for (ContestResult result : places) {
            ladder.at(result.place()).ifPresent(rung -> {
                for (UUID who : result.paid()) {
                    step(contest, "pay " + result.place() + " " + who, () -> payOne(contest, result, rung, pot, who));
                }
            });
        }
    }

    private void payOne(ContestSpec contest, ContestResult result, RewardLadder.Place rung, Pot pot, UUID who) {
        for (Money amount : rung.money()) {
            give(who, amount, contest, result);
        }
        for (Money whole : pot.all()) {
            Money share =
                    pot.shareOf(whole.currency(), rung.potShare(), result.paid().size());
            if (!share.isZero()) {
                give(who, share, contest, result);
            }
        }
        Player online = server.getPlayer(who);
        if (online != null) {
            messages.send(
                    online,
                    Keys.CONTEST_RESULT_PLACED,
                    Text.placeholder("contest", contest.name()),
                    Text.placeholder("place", String.valueOf(result.place())));
            effects.run(online, rung.effects());
        }
        String winner = nameOfPlayer(who);
        List<String> lines = rung.commandsFor(winner);
        if (lines.size() < rung.commands().size()) {
            logger.warn(
                    "{} is not a name an account can have, so the prize commands that name them were skipped", winner);
        }
        scheduler.global(() -> {
            for (String line : lines) {
                server.dispatchCommand(server.getConsoleSender(), line);
            }
        });
    }

    private void give(UUID who, Money amount, ContestSpec contest, ContestResult result) {
        Currency currency = currencies.find(amount.currency()).orElse(null);
        if (currency == null || !currency.isReady()) {
            unpayable(who, amount, contest, result, "currency");
            return;
        }
        if (server.getPlayer(who) == null && !currency.paysOffline()) {
            owed.owe(new OwedRewards.Owed(who, amount, contest.id(), result.place()));
            return;
        }
        payments.payMaybeAway(who, server, currency, amount, paid -> {
            if (!Boolean.TRUE.equals(paid)) {
                unpayable(who, amount, contest, result, "refused");
                return;
            }
            Player online = server.getPlayer(who);
            if (online != null) {
                messages.send(
                        online,
                        Keys.CONTEST_RESULT_PAID,
                        Text.placeholder("contest", contest.name()),
                        Text.placeholder("place", String.valueOf(result.place())),
                        Text.placeholder(
                                "amount",
                                com.uxplima.plots.adapter.outbound.ReadableMoney.of(amount, messages, online)));
            }
        });
    }

    private void unpayable(UUID who, Money amount, ContestSpec contest, ContestResult result, String reason) {
        logger.warn(
                "event=reward_unpayable contest={} place={} player={} amount={} reason={}",
                contest.id(),
                result.place(),
                who,
                amount,
                reason);
    }

    private String nameOf(ContestResult result) {
        return result.team()
                .orElseGet(() -> result.builders().stream()
                        .findFirst()
                        .map(this::nameOfPlayer)
                        .orElse(""));
    }

    private String nameOfPlayer(UUID who) {
        String name = server.getOfflinePlayer(who).getName();
        return name == null ? who.toString() : name;
    }
}
