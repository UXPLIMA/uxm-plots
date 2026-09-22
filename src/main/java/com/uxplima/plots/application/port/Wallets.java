package com.uxplima.plots.application.port;

import java.util.UUID;
import java.util.function.Consumer;

import com.uxplima.plots.domain.Money;
import org.jspecify.annotations.NullMarked;

/**
 * Moving money between players, on whichever thread the money lives on, and saying afterwards.
 *
 * <p>A use case that moves money cannot do it where it runs. It runs on the async lane, and two of the four
 * kinds of currency live inside a player: an item in an inventory, experience on the player. On Folia those
 * are read and written only by the region ticking that player, and a tip moves money between two players who
 * may stand in two regions. So the use case says what should move and in what order, and this decides
 * where each movement happens.
 *
 * <p>Every answer comes back through a callback rather than a return, because the movement may happen a
 * tick later on another thread. Nobody is found is an answer too: it is no, and the money has not moved.
 */
@NullMarked
public interface Wallets {

    /** Take {@code amount} from {@code who}, and say whether it happened. */
    void take(UUID who, Currency currency, Money amount, Consumer<Boolean> then);

    /** Give {@code amount} to {@code who}, and say whether it happened. */
    void give(UUID who, Currency currency, Money amount, Consumer<Boolean> then);

    /** What {@code who} holds in {@code currency}, or nothing when they cannot be reached. */
    void balance(UUID who, Currency currency, Consumer<Money> then);
}
