package com.uxplima.plots.application.port;

import java.util.UUID;

import org.jspecify.annotations.NullMarked;

/**
 * How many extra plots each player has paid for.
 *
 * <p>A count rather than a row per slot. Somebody who buys ten is not holding ten things, they are holding
 * a number, and a row each would be ten rows saying the same word.
 *
 * <p>There is no way to take one back, for the same reason the unlock store has none: refunding somebody
 * by deleting what they bought is a shop that took the money and then took the thing. An operator who wants
 * to undo a purchase gives them a node, which is what nodes are for.
 */
@NullMarked
public interface SlotRepository {

    /** How many this player has bought, which is nought for almost everybody. */
    int of(UUID player);

    /** Add to what they have bought, and say what they now hold. */
    int add(UUID player, int slots);

    /** How many players have bought any, which the doctor reports. */
    int buyers();
}
