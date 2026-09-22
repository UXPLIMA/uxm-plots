package com.uxplima.plots.domain.notice;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * The things worth telling a Discord channel about.
 *
 * <p>Seven, and each one is a different audience. A contest opening goes where the players read; a report
 * filed goes where the staff read; a plot sold goes where whoever watches the economy reads. That is why
 * each has its own address rather than one channel taking the lot: a server with one webhook for
 * everything is a server whose staff channel fills with plot claims until nobody reads it.
 *
 * <p>Each switches off on its own, and the shipped file has every address empty, which is off.
 */
public enum Announcement {

    /** A contest exists and people can start thinking about it. */
    CONTEST_ANNOUNCED,

    /** Building has closed and the voting is open. */
    JUDGING_OPENED,

    /** Somebody won. */
    CONTEST_RESULT,

    /** Somebody reported a build. */
    REPORT_FILED,

    /** Staff decided about one. */
    REPORT_DECIDED,

    /** Somebody took a plot. */
    PLOT_CLAIMED,

    /** A plot changed hands for money. */
    PLOT_SOLD;

    /** The id a file writes, which is the name lowered with hyphens. */
    public String id() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** Read what a file wrote, or nothing when it names none of them. */
    public static Optional<Announcement> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        for (Announcement each : values()) {
            if (each.name().equals(wanted)) {
                return Optional.of(each);
            }
        }
        return Optional.empty();
    }
}
