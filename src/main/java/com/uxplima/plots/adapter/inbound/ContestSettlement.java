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

/**
 * Noticing that a contest is over, and paying its ladder.
 *
 * <p>Nothing here decides whether a contest is over. It asks, on a timer, and the answer comes from the
 * clock and the result store: a contest that is closed and unsettled owes a payout. So a server that was
 * down through the whole judging phase settles it on the first sweep after it comes back, and one that
 * crashed halfway through paying settles nothing twice, because the result was written first.
 *
 * <p>The money goes to everybody behind an entry. A team of four each get what the place pays: a place
 * that paid a team once and asked them to divide it would be a place that started an argument every month.
 * An operator who wants it split writes a share of the pot instead.
 *
 * <p>A winner who is away keeps what a currency can give them and loses what it cannot. This is said out
 * loud in the console rather than remembered, because remembering it would be a second store of who is
 * owed what, and that store is the one that goes wrong.
 */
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

    /** Forgets the entries and the votes of a run that is over, so the next run starts empty. */
    private final java.util.function.Consumer<ContestSpec> forgetting;

    private final BiConsumer<ContestSpec, ContestResult> announcing;
    private final OwedRewards owed;
    private final Logger logger;

    /**
     * @param archiving told what a contest kept, before anybody is paid and before anybody is told. The
     *     entry unfreezes the moment judging closes, so the earliest photograph there is, is the one taken
     *     here.
     * @param announcing told each winning place, with the contest it belongs to, so a channel can be
     *     told. A seam rather than the sender, because settling a contest has nothing to do with whether
     *     anybody is listening on Discord.
     * @param ground told which contest is over, so the plots it handed out go back to the pool or stay
     *     with the entrants. Told after the archiving and not before: the build that won has to be on disk
     *     before any ground is cleared.
     * @param placed told the builder and the place they took, so whoever follows that builder hears about
     *     it. A seam rather than the notices themselves, because a contest being settled has nothing to do
     *     with who is listening and a settlement that knew would be a settlement nobody can test without a
     *     follow store.
     */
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

    /**
     * Look at every contest and settle whatever is over.
     *
     * <p>Runs on the async lane, because it reads the entries, the votes and the results. Cheap: a server
     * with a dozen contests reads a dozen clocks and one map, and only the contest that has just ended
     * does any work at all.
     *
     * <p>Requirement fifty seven says a contest may repeat, and that is what the order at the end is
     * about. Settling asks whether <b>this run</b> has been settled rather than whether the contest ever
     * was, and the run is forgotten once it has been paid, archived and handed back.
     */
    public void sweep() {
        for (ContestSpec contest : contests.all()) {
            if (settling.run(contest) instanceof SettleContest.Outcome.Settled settled) {
                // Before the announcement and before the money. Judging has just closed, so the entry is
                // no longer frozen and the owner may start building on it the second they are told they
                // won. This is the earliest photograph there is.
                // Each step on its own. The result is already written, so a contest is never settled twice:
                // a webhook that threw while the winner was announced stopped the sweep before anybody was
                // paid, and nothing would ever pay them.
                step(contest, "archive", () -> archiving.accept(contest, settled.places()));
                step(contest, "announce", () -> announce(contest, settled.places()));
                step(contest, "ladder", () -> pay(contest, settled.places()));
                // Last but one. Everything above has read the entries and the plots as they were during
                // the contest, and this is what changes them.
                step(contest, "ground", () -> ground.accept(contest));
                // And then the run is over. A contest that repeats is one file read again and again, so
                // anything left behind is next week's problem: last week's standing, a capacity that is
                // already full, everybody who entered once told they have entered again, and a pool that
                // hands its ground back handing back plots it handed back last time. The result is what
                // survives, which is the only stored half of a contest anyway.
                step(contest, "forget", () -> forgetting.accept(contest));
            }
        }
    }

    /**
     * Run one step of a settlement, and say in the console when it failed rather than stopping the rest.
     *
     * <p>The one thing a settlement may not do is stop halfway: its result is written before it starts, so
     * whatever it did not reach is never reached.
     */
    private void step(ContestSpec contest, String what, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException failed) {
            logger.warn("event=settlement_step_failed contest={} step={}", contest.id(), what, failed);
        }
    }

    /**
     * Tell the server who won, which is the whole reason a contest is worth running.
     *
     * <p>The roster belongs to the global region, so it is read there rather than on the lane this sweep
     * runs on. Every player is told one at a time, because each of them reads it in their own language: a
     * single rendered line broadcast to the server would be the winner announced in whatever language the
     * console happens to be set to.
     */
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

    /** Pay every place the ladder reaches. */
    private void pay(ContestSpec contest, List<ContestResult> places) {
        RewardLadder ladder = ladders.apply(contest.id());
        Pot pot = pots.apply(contest.id());
        for (ContestResult result : places) {
            ladder.at(result.place()).ifPresent(rung -> {
                for (UUID who : result.paid()) {
                    // One payee at a time, so one that fails leaves everybody after them paid.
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
            // Divided among the team. Every member used to take the whole share, so a team of four placed
            // first on half the pot was paid twice the pot: money nobody had paid in, which is the one thing
            // the pot's rounding down exists to prevent.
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
        // On the global region. This runs on the async lane, where Paper refuses a command outright: the
        // first prize command threw, after the result was written, so every place after it went unpaid and a
        // settled contest is never settled again.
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

    /**
     * Hand one amount over, and say so in the console when it could not be handed over.
     *
     * <p>A currency that lives inside a player cannot reach one who is asleep, and a contest closes at an hour
     * nobody picks, so an away winner is the usual case. It was told rather than remembered, to keep a second
     * ledger out, and the prize was gone. It is owed now, and paid when they next join; the result itself is
     * still written once and never changes.
     */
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
        // Through the seam that knows where money lives. An absent winner used to be paid straight from the
        // settlement sweep, which runs on the async lane, rather than on the lane the currency moves on.
        payments.payMaybeAway(who, server, currency, amount, paid -> {
            if (!Boolean.TRUE.equals(paid)) {
                unpayable(who, amount, contest, result, "refused");
                return;
            }
            // Said, each amount as it lands. A winner read that they had placed and never what it paid them, so a
            // prize in money looked like no prize at all.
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

    /** A reward that did not reach its winner, written down with what an operator needs to pay it by hand. */
    private void unpayable(UUID who, Money amount, ContestSpec contest, ContestResult result, String reason) {
        logger.warn(
                "event=reward_unpayable contest={} place={} player={} amount={} reason={}",
                contest.id(),
                result.place(),
                who,
                amount,
                reason);
    }

    /** What a result is called: the team, or the one builder behind it. */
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
