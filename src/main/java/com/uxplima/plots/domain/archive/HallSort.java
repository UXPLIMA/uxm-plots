package com.uxplima.plots.domain.archive;

import java.time.Instant;
import java.util.Comparator;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import com.uxplima.plots.domain.contest.ArchivedBuild;

/**
 * The orders a hall of fame can be read in.
 *
 * <p>Every one of them ends in the contest and the place, for the same reason the gallery's orders end in
 * the plot id: two builds kept in the same second would otherwise come back in whatever order the list
 * happened to hold, and a page two that repeats a row from page one is a defect nobody can describe.
 */
public enum HallSort {

    /** The most recent contest first, which is what somebody opening this wants to see. */
    NEWEST,

    /** The oldest first, which is where a server's history starts. */
    OLDEST,

    /** Every first place before every second, whatever year it was won. */
    PLACE,

    /** The highest scoring build first, across every contest the server has ever run. */
    SCORE;

    /** What the hall opens on. */
    public static final HallSort DEFAULT = NEWEST;

    /** Read what a window file or a command wrote, or nothing when it names no order. */
    public static Optional<HallSort> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (HallSort sort : values()) {
            if (sort.name().equals(wanted)) {
                return Optional.of(sort);
            }
        }
        return Optional.empty();
    }

    /** The id a file and a command write, which is the name lowered. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Best first, by what this order means by best.
     *
     * <p>The newest and the oldest go by when each contest closed, which is {@code closedAt}, and not by when each
     * build was kept: the builds of one contest are kept a moment apart, in no particular order, and a contest read
     * by newest came out 4, 2, 8, 7, 5, 6, 1, 3, 9. Within one contest the places run in order.
     */
    public Comparator<ArchivedBuild> best(Function<ArchivedBuild, Instant> closedAt) {
        Objects.requireNonNull(closedAt, "closedAt");
        Comparator<ArchivedBuild> by =
                switch (this) {
                    case NEWEST -> Comparator.comparing(closedAt).reversed();
                    case OLDEST -> Comparator.comparing(closedAt);
                    case PLACE -> Comparator.comparingInt(ArchivedBuild::place);
                    case SCORE ->
                        Comparator.comparingDouble(ArchivedBuild::score).reversed();
                };
        return by.thenComparing(ArchivedBuild::contest).thenComparingInt(ArchivedBuild::place);
    }
}
