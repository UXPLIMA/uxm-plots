package com.uxplima.plots.domain.contest;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Where a contest is in its life.
 *
 * <p>Five, in this order, and a contest is always in exactly one of them. There is no sixth for "not
 * started yet" and none for "something went wrong": a contest before its announcement is announced in the
 * future, which is a time rather than a state.
 */
public enum ContestPhase {

    /** It has been said, and the theme may still be hidden. Nobody may enter yet. */
    ANNOUNCED,

    /** Entries are open and people are building. */
    BUILDING,

    /**
     * Building is over and judging has not started.
     *
     * <p>The gap matters. Without it an entrant is still laying blocks while the first voters walk round,
     * and a build judged halfway through is a build judged unfairly in both directions.
     */
    LOCKED,

    /** People are voting, and the entries cannot be touched. */
    JUDGING,

    /** It is over. The result stands and the archive holds it. */
    CLOSED;

    /** Whether an entry may be edited while the contest is in this phase. */
    public boolean entriesAreOpen() {
        return this == BUILDING;
    }

    /**
     * Whether an entry is frozen: no edit, no snapshot restore, no template, no reset.
     *
     * <p>From the moment building ends until judging closes. Without this an entrant repairs their build
     * while people are voting on it, which is the oldest way to win a contest in this market.
     */
    public boolean entriesAreFrozen() {
        return this == LOCKED || this == JUDGING;
    }

    /** Whether somebody may join at all. */
    public boolean acceptsEntries() {
        return this == BUILDING;
    }

    /** The id a file and a command write, which is the name lowered. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Read what a file or a command wrote, or nothing when it names no phase. */
    public static Optional<ContestPhase> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (ContestPhase phase : values()) {
            if (phase.name().equals(wanted)) {
                return Optional.of(phase);
            }
        }
        return Optional.empty();
    }
}
