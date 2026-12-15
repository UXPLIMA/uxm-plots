package com.uxplima.plots.domain.report;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.NoteText;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.Nullable;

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

    public static Report filed(PlotId plot, UUID reporter, NoteText reason, Instant when) {
        return new Report(plot, reporter, reason, when, ReportState.OPEN, null, null);
    }

    public Report decided(ReportState decision, UUID by, Instant when) {
        Objects.requireNonNull(decision, "decision");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(when, "when");
        if (decision.isOpen()) {
            throw new IllegalArgumentException("a decision cannot be to leave it open");
        }
        return new Report(plot, reporter, reason, filedAt, decision, by, when);
    }

    public Optional<UUID> decider() {
        return Optional.ofNullable(decidedBy);
    }

    public Optional<Instant> decidedOn() {
        return Optional.ofNullable(decidedAt);
    }

    public boolean is(UUID who, Instant when) {
        return reporter.equals(who) && filedAt.equals(when);
    }
}
