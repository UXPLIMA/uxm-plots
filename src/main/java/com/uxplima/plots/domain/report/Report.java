package com.uxplima.plots.domain.report;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.NoteText;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.Nullable;

/**
 * Somebody saying there is something wrong with a build.
 *
 * <p>Named by the plot, the reporter and the moment, like a guestbook note and for the same reason: that is
 * how a member of staff refers to one, and a generated number would be a second thing to store and to show
 * them.
 *
 * <p>The same person cannot report the same plot twice while their report is open. Once it has been decided
 * they may report it again, because a build that was cleaned in March can be wrong again in June, and a
 * plugin that refused the second report would be a plugin that stops working after the first month.
 *
 * <p>The reason is checked the way a guestbook note is. It is read by staff in a window, so a reporter who
 * could write markup into it could repaint the queue.
 *
 * @param plot which build
 * @param reporter who said so
 * @param reason what they said
 * @param filedAt when they said it
 * @param state where it has got to
 * @param decidedBy who decided, or null while it is open
 * @param decidedAt when they decided, or null while it is open
 */
public record Report(
        PlotId plot,
        UUID reporter,
        NoteText reason,
        Instant filedAt,
        ReportState state,
        @Nullable UUID decidedBy,
        @Nullable Instant decidedAt) {

    public Report {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(reporter, "reporter");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(filedAt, "filedAt");
        Objects.requireNonNull(state, "state");
        if (state.isOpen() && (decidedBy != null || decidedAt != null)) {
            throw new IllegalArgumentException("an open report cannot have been decided");
        }
        if (!state.isOpen() && (decidedBy == null || decidedAt == null)) {
            throw new IllegalArgumentException("a decided report has to say who decided it and when");
        }
    }

    /** A report the moment it is filed. */
    public static Report filed(PlotId plot, UUID reporter, NoteText reason, Instant when) {
        return new Report(plot, reporter, reason, when, ReportState.OPEN, null, null);
    }

    /** The same report, decided. */
    public Report decided(ReportState decision, UUID by, Instant when) {
        Objects.requireNonNull(decision, "decision");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(when, "when");
        if (decision.isOpen()) {
            throw new IllegalArgumentException("a decision cannot be to leave it open");
        }
        return new Report(plot, reporter, reason, filedAt, decision, by, when);
    }

    /** Who decided, when somebody has. */
    public Optional<UUID> decider() {
        return Optional.ofNullable(decidedBy);
    }

    /** When it was decided, when it has been. */
    public Optional<Instant> decidedOn() {
        return Optional.ofNullable(decidedAt);
    }

    /** Whether this is the report somebody named, which is the reporter and the moment together. */
    public boolean is(UUID who, Instant when) {
        return reporter.equals(who) && filedAt.equals(when);
    }
}
