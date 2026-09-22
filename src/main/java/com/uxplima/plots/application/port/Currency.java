package com.uxplima.plots.application.port;

import java.util.UUID;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import org.jspecify.annotations.NullMarked;

/**
 * One way to pay.
 *
 * <p>This plugin holds several at once and owns none of them. Two are its own: experience, and an item such
 * as a diamond. The rest are bridges to an economy plugin a server may or may not have, and a bridge whose
 * plugin is absent is a currency that is simply not ready. Nothing fails to start over one, and installing
 * the plugin later changes nothing here.
 *
 * <p>Every method takes a player id rather than a player, because the builder being tipped is often away.
 * A currency that cannot reach an absent player says so through {@link #paysOffline()} and the caller
 * decides what to do about it.
 *
 * <p>A payment goes through one of these and never through another plugin's command. A plugin that paid by
 * running {@code eco give} is a plugin that cannot tell whether the money arrived, cannot be tested, and
 * hands whoever writes the amount a console command.
 */
@NullMarked
public interface Currency {

    CurrencyId id();

    /** Whether this currency can be used right now. A bridge with no plugin behind it is not ready. */
    boolean isReady();

    /** Whether an absent player can be paid directly. Experience cannot; a balance in a database can. */
    boolean paysOffline();

    /**
     * Whether this money lives inside the player, so it moves only on the thread of the region ticking them.
     *
     * <p>For every currency but one this is the other side of {@link #paysOffline()}: an item and experience
     * live in the player and cannot reach one who is away, and a balance in a database can and may block. A
     * Treasury balance is the one that is both: it cannot be reached for an absent player, because its API
     * takes a player, and it waits on its economy for every answer, so it must never move on a region's
     * thread. That one says so; everything else answers the way it always did.
     */
    default boolean livesInThePlayer() {
        return !paysOffline();
    }

    /**
     * Whether this currency counts in whole numbers only.
     *
     * <p>Experience and items do. Half a diamond cannot be paid, and a plugin that accepted the price would
     * take money it could not give back, so the amount is refused rather than rounded.
     */
    boolean isWhole();

    /** What one player has. */
    Money balanceOf(UUID player);

    /**
     * Take {@code amount} from {@code player}, and say whether it happened.
     *
     * <p>False means nothing moved: not enough money, or the player is not reachable. It is never a partial
     * take, because a partial take is money nobody can account for.
     */
    boolean take(UUID player, Money amount);

    /** Give {@code amount} to {@code player}, and say whether it happened. */
    boolean give(UUID player, Money amount);
}
