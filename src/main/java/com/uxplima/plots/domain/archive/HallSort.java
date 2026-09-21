package com.uxplima.plots.domain.archive;

import java.util.Comparator;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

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

    /** Best first, by whatever this order means by best. */
    public Comparator<ArchivedBuild> best() {
        Comparator<ArchivedBuild> by =
                switch (this) {
                    case NEWEST ->
                        Comparator.comparing(ArchivedBuild::archivedAt).reversed();
                    case OLDEST -> Comparator.comparing(ArchivedBuild::archivedAt);
                    case PLACE -> Comparator.comparingInt(ArchivedBuild::place);
                    case SCORE ->
                        Comparator.comparingDouble(ArchivedBuild::score).reversed();
                };
        return by.thenComparing(ArchivedBuild::contest).thenComparingInt(ArchivedBuild::place);
    }
}
