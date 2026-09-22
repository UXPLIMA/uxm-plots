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
        Objects.requireNonNull(payee, "payee");
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(then, "then");
        if (currency.paysOffline()) {
            // Through the same supplier every other path here uses. One shape moving money on the async
            // lane rather than two, and the condition that makes it safe is the one line above.
            offLane(() -> currency.give(payee, amount), then);
            return;
        }
        // It lives in the player, so the player has to be found before it can move, and the roster belongs
        // to the global region.
        scheduler.global(() -> {
            Player here = server.getPlayer(payee);
            if (here == null) {
                scheduler.async(() -> then.accept(false));
                return;
            }
            pay(here, currency, amount, then);
        });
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
        if (currency.paysOffline()) {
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
