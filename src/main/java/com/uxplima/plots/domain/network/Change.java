package com.uxplima.plots.domain.network;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * What one server tells the others has happened.
 *
 * <p><b>A change says what changed and never what it changed to.</b> A message reading "plot creative:0;0
 * changed" makes the other servers read the row; a message carrying the plot's contents would be a second
 * copy of the truth travelling beside the first, arriving in a different order, and the two would disagree
 * the first time anybody claimed and renamed a plot in the same second. The database is already the answer,
 * and this is only a tap on the shoulder.
 *
 * <p>That is also what makes the transport swappable. A tap on the shoulder can be a Redis frame or a row
 * in a table that everybody polls, and nothing above cares which.
 *
 * <p>There is deliberately no message for the boards. Every server rebuilds its own on its own timer, and
 * what they are built from is refreshed by {@link #PLOT} and {@link #VOTE}, so a board message would be
 * every server telling every other to do what it was already about to do.
 */
public enum Change {

    /** A plot was claimed, sold, abandoned, renamed, merged or had a flag set. */
    PLOT,

    /** Somebody rated a plot, or a contest vote was cast. */
    VOTE,

    /** A contest moved on, or was settled. */
    CONTEST,

    /** Somebody bought something, or their slots changed. */
    PURSE;

    /** The id that goes on the wire, which is the name lowered. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Read what came off the wire, or nothing when it is not one of ours. */
    public static Optional<Change> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (Change change : values()) {
            if (change.name().equals(wanted)) {
                return Optional.of(change);
            }
        }
        return Optional.empty();
    }
}
