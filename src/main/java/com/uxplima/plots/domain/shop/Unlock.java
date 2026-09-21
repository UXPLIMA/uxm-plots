package com.uxplima.plots.domain.shop;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Something a player owns for good.
 *
 * <p><b>Bought once and used anywhere.</b> Not on a plot, not for a month, not until they abandon the plot
 * they bought it for: a player who paid for a disc owns that disc, and it is theirs on every plot they will
 * ever hold. A shop that sold the same thing twice because somebody moved house is a shop people stop
 * buying from, and it is the shape every competitor in this market ends up with because their unlocks hang
 * off a plot row.
 *
 * <p>Kept by kind and id rather than by anything typed. The kind is a namespace, so the floors and the walls
 * join the discs later without a second table and without anybody deciding whether a floor called
 * {@code cat} is the disc called {@code cat}.
 *
 * <p>Nothing here knows a price. What something cost is in the catalogue and it is read the day somebody
 * buys; an unlock that remembered the price would be a row disagreeing with the file the first time an
 * operator changed their mind, and there is nothing useful to do with the disagreement.
 *
 * @param kind which catalogue it came from
 * @param entry its id in that catalogue
 * @param boughtAt when it was bought, which is what an operator reads when somebody asks
 */
public record Unlock(UUID player, String kind, String entry, Instant boughtAt) {

    public Unlock {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(boughtAt, "boughtAt");
        if (kind.isBlank() || entry.isBlank()) {
            throw new IllegalArgumentException("an unlock has to say what it is");
        }
    }

    /** Whether this is the thing being asked about, whichever way either of them was typed. */
    public boolean is(String otherKind, String otherEntry) {
        Objects.requireNonNull(otherKind, "otherKind");
        Objects.requireNonNull(otherEntry, "otherEntry");
        return kind.equalsIgnoreCase(otherKind) && entry.equalsIgnoreCase(otherEntry);
    }
}
