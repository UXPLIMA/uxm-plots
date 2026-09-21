package com.uxplima.plots.domain.contest;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * What a player enters a contest with.
 *
 * <p>Two answers and they make different contests. Entering with a plot you already own is a showcase:
 * everybody brings what they have been building for a month. A fresh plot is a competition: everybody
 * starts with the same square of grass on the same day, and the only thing being judged is what they did
 * in the time.
 *
 * <p>A server wants both at different times, so it is written per contest and not per server.
 */
public enum EntryMode {

    /** The entrant names a plot they already hold. */
    OWN_PLOT,

    /**
     * The contest hands every entrant a fresh equal plot.
     *
     * <p>Out of an area the operator set aside, so the contest's plots are not mixed in with everybody's
     * homes and what happens to them afterwards is one decision rather than a hundred.
     */
    FRESH_PLOT;

    /** The id a file writes, which is the name lowered with a hyphen. */
    public String id() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** Read what a file wrote, or nothing when it names no mode. */
    public static Optional<EntryMode> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        for (EntryMode mode : values()) {
            if (mode.name().equals(wanted)) {
                return Optional.of(mode);
            }
        }
        return Optional.empty();
    }
}
