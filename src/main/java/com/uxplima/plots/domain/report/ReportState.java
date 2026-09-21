package com.uxplima.plots.domain.report;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * What has happened to a report.
 *
 * <p>Four, and three of them are endings. The three endings are different on purpose: a member of staff who
 * could only say "done" would leave nobody able to tell a build that was fixed from a build that was never
 * wrong, and the reporter who was right deserves a different answer from the one who was not.
 */
public enum ReportState {

    /** Nobody has looked at it yet. */
    OPEN,

    /** There was something wrong and it has been dealt with. The reporter is paid. */
    VALID,

    /** There was something wrong and staff tidied it themselves. The reporter is paid. */
    CLEANED,

    /** There was nothing wrong. Nobody is paid and nobody is punished. */
    UNFOUNDED;

    /** Whether this is still waiting for somebody. */
    public boolean isOpen() {
        return this == OPEN;
    }

    /**
     * Whether the reporter was right, which is what decides whether they are paid.
     *
     * <p>Cleaned counts. Somebody who reported a build that staff then fixed was as right as somebody who
     * reported one that was taken down, and paying only for the second would teach players to report the
     * worst things and ignore the rest.
     */
    public boolean paysTheReporter() {
        return this == VALID || this == CLEANED;
    }

    /** The id a command writes, which is the name lowered. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Read what somebody typed, or nothing when it names no decision. */
    public static Optional<ReportState> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (ReportState state : values()) {
            if (state.name().equals(wanted)) {
                return Optional.of(state);
            }
        }
        return Optional.empty();
    }
}
