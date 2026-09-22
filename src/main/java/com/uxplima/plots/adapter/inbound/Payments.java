package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.function.Consumer;

import org.bukkit.entity.Player;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

/**
 * Moving money on whichever thread the money lives on.
 *
 * <p>Two of the four currencies live inside the player: an item is in their inventory and experience is on
 * them. On Folia those can only be read and written by the region ticking that player, and a plugin that
 * took a diamond from the async lane is a plugin that throws on the first server that matters. The other
 * two live in a database and must not be touched from a region thread at all, because they may block.
 *
 * <p>So the lane is chosen from the currency rather than from the caller. {@link Currency#paysOffline()} is
 * the question that answers it: a currency that cannot reach a player who is away is one that lives inside
 * them, and one that can is one that does not. That is true of all four types and it is why there is no
 * second method saying nearly the same thing.
 *
 * <p>Nothing here blocks. The answer comes back through a callback on the async lane, so a caller that has
 * more to do after the money moves is written as one chain rather than as a wait.
 */
@NullMarked
public final class Payments {

    private final Scheduler scheduler;

    public Payments(Scheduler scheduler) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    /** Take {@code amount} from {@code payer}, and say on the async lane whether it happened. */
    public void charge(Player payer, Currency currency, Money amount, Consumer<Boolean> then) {
        move(payer, currency, () -> currency.take(payer.getUniqueId(), amount), then);
    }

    /** Give {@code amount} to {@code payee}, and say on the async lane whether it happened. */
    public void pay(Player payee, Currency currency, Money amount, Consumer<Boolean> then) {
        move(payee, currency, () -> currency.give(payee.getUniqueId(), amount), then);
    }

    /**
     * Give {@code amount} to somebody who may not be here, and say on the async lane whether it happened.
     *
     * <p>The other {@code pay} needs a player because it is paying somebody who just did something. This
     * one is for paying somebody who is not in the conversation: the seller of a plot, who may be asleep.
     *
     * <p>A currency that lives inside a player cannot reach one who is away, and the caller has to have
     * decided what to do about that before it gets here. This says no rather than guessing: the money has
     * not moved, and a caller that treated that as a yes would be a caller giving a plot away.
     */
    public void payMaybeAway(
            java.util.UUID payee, org.bukkit.Server server, Currency currency, Money amount, Consumer<Boolean> then) {
        maybeAway(
                payee,
                server,
                currency,
                () -> currency.give(payee, amount),
                (here, said) -> pay(here, currency, amount, said),
                then);
    }

    /**
     * Take {@code amount} back from somebody who may not be here, and say whether it happened.
     *
     * <p>The other half of {@link #payMaybeAway}, and it exists because there was no way to undo one.
     * A sale that is paid for and then refused has to put two people back where they were, and putting the
     * seller back means taking the money off them again. Without this the only verb to hand was the one
     * that gives, so the code that meant "undo" <b>paid the seller a second time</b> and refunded the
     * buyer as well: one failed sale made two prices out of nothing.
     *
     * <p>It can say no, and a caller has to read that. A seller who has spent the money, or who is away
     * with a currency that lives inside them, keeps what they were paid, and the only honest thing left
     * is to write down everything an operator needs to put it right by hand.
     */
    public void chargeMaybeAway(
            java.util.UUID payer, org.bukkit.Server server, Currency currency, Money amount, Consumer<Boolean> then) {
        maybeAway(
                payer,
                server,
                currency,
                () -> currency.take(payer, amount),
                (here, said) -> charge(here, currency, amount, said),
                then);
    }

    /**
     * Move money to or from somebody who may not be here.
     *
     * <p>The lane is the currency's, the same as everywhere else here. What is different is that the
     * person may not exist to have a lane: a currency that lives inside a player cannot reach one who is
     * away, so the roster is read on the global region first and the answer is no when nobody is found.
     */
    private void maybeAway(
            java.util.UUID who,
            org.bukkit.Server server,
            Currency currency,
            java.util.function.BooleanSupplier offLane,
            java.util.function.BiConsumer<Player, Consumer<Boolean>> onTheirOwnLane,
            Consumer<Boolean> then) {
        Objects.requireNonNull(who, "who");
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(then, "then");
        if (currency.paysOffline()) {
            // Through the same supplier every other path here uses. One shape moving money on the async
            // lane rather than two, and the condition that makes it safe is the one line above.
            offLane(offLane, then);
            return;
        }
        // It lives in the player, so the player has to be found before it can move, and the roster belongs
        // to the global region.
        scheduler.global(() -> {
            Player here = server.getPlayer(who);
            if (here == null) {
                scheduler.async(() -> then.accept(false));
                return;
            }
            onTheirOwnLane.accept(here, then);
        });
    }

    /**
     * Read what somebody who may not be here holds, and say it on the async lane.
     *
     * <p>A balance is read where the money lives, for the same reason it is moved there: counting the
     * diamonds in an inventory is reading that inventory. Nobody found reads as nothing held, which is what
     * a currency that cannot reach them would say anyway.
     */
    public void balanceMaybeAway(
            java.util.UUID who,
            org.bukkit.Server server,
            Currency currency,
            Consumer<com.uxplima.plots.domain.Money> then) {
        Objects.requireNonNull(who, "who");
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(then, "then");
        java.util.function.Supplier<com.uxplima.plots.domain.Money> reading = () -> currency.balanceOf(who);
        if (currency.paysOffline()) {
            // Through a supplier, the way every other off-lane path here moves money, and for the same
            // reason: the condition that makes the async lane safe is the one line above.
            offLane(reading, then);
            return;
        }
        scheduler.global(() -> {
            Player here = server.getPlayer(who);
            if (here == null) {
                scheduler.async(() -> then.accept(com.uxplima.plots.domain.Money.zero(currency.id())));
                return;
            }
            if (!currency.livesInThePlayer()) {
                // Here, and not inside them: a Treasury balance, which waits on its economy and so is read on
                // the async lane once the player is known to be here to read it for.
                offLane(reading, then);
                return;
            }
            scheduler.entity(here, () -> {
                com.uxplima.plots.domain.Money held = reading.get();
                scheduler.async(() -> then.accept(held));
            });
        });
    }

    /** Read money that does not live inside a player, which is the only kind the async lane may touch. */
    private <T> void offLane(java.util.function.Supplier<T> reading, Consumer<T> then) {
        scheduler.async(() -> then.accept(reading.get()));
    }

    /** Move money that does not live inside a player, which is the only kind the async lane may touch. */
    private void offLane(java.util.function.BooleanSupplier moving, Consumer<Boolean> then) {
        scheduler.async(() -> then.accept(moving.getAsBoolean()));
    }

    private void move(
            Player who, Currency currency, java.util.function.BooleanSupplier moving, Consumer<Boolean> then) {
        Objects.requireNonNull(who, "who");
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(then, "then");
        if (!currency.livesInThePlayer()) {
            offLane(moving, then);
            return;
        }
        // It lives in the player, so it moves on the player's own lane, and the answer goes back to the
        // async lane because whatever happens next reads the storage.
        scheduler.entity(who, () -> {
            boolean moved = moving.getAsBoolean();
            scheduler.async(() -> then.accept(moved));
        });
    }
}
