package com.uxplima.plots.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.ReportRepository;
import com.uxplima.plots.domain.NoteText;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.report.Report;
import com.uxplima.plots.domain.report.ReportState;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class Reports {

    public record Rules(int maxLength, List<String> forbidden, Duration cooldown) {

        public Rules {
            Objects.requireNonNull(forbidden, "forbidden");
            Objects.requireNonNull(cooldown, "cooldown");
            forbidden = List.copyOf(forbidden);
            if (maxLength < 1) {
                throw new IllegalArgumentException("reports.max-length must be at least 1, got " + maxLength);
            }
        }
    }

    @NullMarked
    public sealed interface Outcome {

        record Filed(Report report) implements Outcome {}

        record Decided(Report report, boolean paysTheReporter) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record TheirOwn(Plot plot) implements Outcome {}

        record AlreadyOpen(Report report) implements Outcome {}

        record TooSoon(Duration left) implements Outcome {}

        record TooLong(int limit) implements Outcome {}

        record NotAllowed(String why) implements Outcome {}

        record NoSuchReport(PlotId id) implements Outcome {}

        record AlreadyDecided(Report report) implements Outcome {}

        record YourOwnReport(Report report) implements Outcome {}
    }

    private final PlotRepository plots;
    private final ReportRepository reports;
    private final Supplier<Rules> rules;
    private final Clock clock;

    public Reports(PlotRepository plots, ReportRepository reports, Supplier<Rules> rules, Clock clock) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.reports = Objects.requireNonNull(reports, "reports");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Outcome file(UUID reporter, PlotId plot, String written) {
        Objects.requireNonNull(reporter, "reporter");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(written, "written");

        Optional<Plot> held = plots.find(plot);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(plot);
        }
        if (held.get().isOwner(reporter) || held.get().isMember(reporter)) {
            return new Outcome.TheirOwn(held.get());
        }
        PlotId build = held.get().id();
        Optional<Report> already = reports.openBy(build, reporter);
        if (already.isPresent()) {
            return new Outcome.AlreadyOpen(already.get());
        }
        Rules current = rules.get();
        Optional<Duration> wait = waitLeft(reporter, current, clock.instant());
        if (wait.isPresent()) {
            return new Outcome.TooSoon(wait.get());
        }
        if (written.strip().length() > current.maxLength()) {
            return new Outcome.TooLong(current.maxLength());
        }
        NoteText reason;
        try {
            reason = NoteText.of(written, current.maxLength(), current.forbidden());
        } catch (IllegalArgumentException refused) {
            return new Outcome.NotAllowed(Objects.requireNonNullElse(refused.getMessage(), ""));
        }
        Report filed = Report.filed(build, reporter, reason, clock.instant());
        reports.save(filed);
        return new Outcome.Filed(filed);
    }

    private Optional<Duration> waitLeft(UUID reporter, Rules current, Instant now) {
        if (current.cooldown().isZero() || current.cooldown().isNegative()) {
            return Optional.empty();
        }
        return reports.lastFiledBy(reporter)
                .map(last -> current.cooldown().minus(Duration.between(last, now)))
                .filter(left -> !left.isNegative() && !left.isZero());
    }

    public Outcome decide(UUID staff, PlotId plot, UUID reporter, Instant filedAt, ReportState decision) {
        Objects.requireNonNull(staff, "staff");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(reporter, "reporter");
        Objects.requireNonNull(filedAt, "filedAt");
        Objects.requireNonNull(decision, "decision");

        Optional<Report> held = reports.find(plot, reporter, filedAt);
        if (held.isEmpty()) {
            return new Outcome.NoSuchReport(plot);
        }
        if (!held.get().state().isOpen()) {
            return new Outcome.AlreadyDecided(held.get());
        }
        if (held.get().reporter().equals(staff)) {
            return new Outcome.YourOwnReport(held.get());
        }
        Report decided = held.get().decided(decision, staff, clock.instant());
        reports.save(decided);
        return new Outcome.Decided(decided, decision.paysTheReporter());
    }

    public List<Report> open() {
        return reports.open();
    }
}
