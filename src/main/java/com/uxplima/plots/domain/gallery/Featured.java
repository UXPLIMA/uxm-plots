package com.uxplima.plots.domain.gallery;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * One build in one of the two rows the gallery draws above its ranking.
 *
 * <p><b>Whether it is showing is worked out and never stored.</b> A row holds a start and an end, and
 * every draw compares them against the clock. A column saying "showing" would be a column that is wrong
 * between the moment a sponsorship runs out and the moment a sweep gets to it, which is exactly the moment
 * somebody paid for and did not get.
 *
 * @param plot the build
 * @param row which of the two rows it is in
 * @param by who put it there: the staff member who pinned it, or the player who paid
 * @param from when it started showing
 * @param until when it stops, which for a pinned build is as far away as an operator wants
 */
@NullMarked
public record Featured(PlotId plot, Showcase row, UUID by, Instant from, Instant until) {

    /**
     * When a row that does not end, ends.
     *
     * <p>A date rather than {@code Instant.MAX}, because the store writes milliseconds and the largest
     * instant there is does not fit in one: a row written as {@code Long.MAX_VALUE} cannot be read back.
     * The last day of the year nine thousand nine hundred and ninety nine fits, reads back as itself, and
     * is a long enough time for a pinned build.
     */
    public static final Instant FOREVER = Instant.parse("9999-12-31T23:59:59Z");

    public Featured {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(row, "row");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(until, "until");
        if (until.isBefore(from)) {
            throw new IllegalArgumentException("a row that ends before it starts shows nothing");
        }
    }

    /** Whether this is on the wall at {@code now}. */
    public boolean showingAt(Instant now) {
        Objects.requireNonNull(now, "now");
        return !now.isBefore(from) && now.isBefore(until);
    }
}
