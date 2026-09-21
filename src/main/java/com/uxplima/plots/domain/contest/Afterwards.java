package com.uxplima.plots.domain.contest;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * What happens to a plot a contest handed out, once the contest is over.
 *
 * <p>Two answers and they suit different servers. A competition that runs every month wants its ground
 * back, or the twelfth one has nowhere to put anybody. A one-off wants the entrants to keep what they made,
 * which costs the server a plot each and is a prize worth more than most reward ladders.
 *
 * <p>It is written in the contest's own file, because the answer belongs to the contest and not to the
 * server: the same server runs both kinds in the same year.
 */
public enum Afterwards {

    /**
     * The ground goes back so the next contest can use it.
     *
     * <p>The build is kept in the archive first. That ordering is not negotiable and it is what makes this
     * safe to offer: the thing that won is on disk before the ground is cleared, and the hall of fame can
     * still stand it up years later.
     */
    RETURN_TO_THE_POOL,

    /**
     * The entrant keeps it.
     *
     * <p>This is the one place in this plugin where entering a contest changes who owns a plot, and it
     * happens at the end, once, because the operator asked for it in writing.
     */
    LEAVE_WITH_THE_ENTRANT;

    /** What a file falls back to, which is the one that does not quietly give the server away. */
    public static final Afterwards DEFAULT = RETURN_TO_THE_POOL;

    /** The id a file writes, which is the name lowered with hyphens. */
    public String id() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** Read what a file wrote, or nothing when it names none of them. */
    public static Optional<Afterwards> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        for (Afterwards each : values()) {
            if (each.name().equals(wanted)) {
                return Optional.of(each);
            }
        }
        return Optional.empty();
    }
}
