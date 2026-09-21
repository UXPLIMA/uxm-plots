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

    private void move(
            Player who, Currency currency, java.util.function.BooleanSupplier moving, Consumer<Boolean> then) {
        Objects.requireNonNull(who, "who");
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(then, "then");
        if (currency.paysOffline()) {
            scheduler.async(() -> then.accept(moving.getAsBoolean()));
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
