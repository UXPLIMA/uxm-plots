package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.Money;

/**
 * Contest prizes that could not be handed over when the contest closed, kept until their winner is here.
 *
 * <p>A currency that lives inside a player, the item currency this plugin ships among them, cannot reach one who
 * is away, and a contest closes at an hour nobody picks. So the winner who was asleep when it closed was the usual
 * case, and their prize was logged and gone. It is written here instead, and paid the next time they join.
 *
 * <p>It is a queue and not a ledger of the contest: the result is written once and never changes, and a row here
 * only says what is still to be handed over. Taking a player's rows removes them, so nothing is paid twice.
 */
public interface OwedRewards {

    /** One prize still to hand over: how much, and for what, so the player can be told. */
    record Owed(UUID player, Money amount, String contest, int place) {

        public Owed {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(amount, "amount");
            Objects.requireNonNull(contest, "contest");
        }
    }

    /** Write a prize down to be handed over later. */
    void owe(Owed owed);

    /** Everything this player is owed, taken off the list as it is read. */
    List<Owed> takeAll(UUID player);
}
