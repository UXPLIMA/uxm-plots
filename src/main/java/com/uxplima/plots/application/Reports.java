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

/**
 * Somebody saying a build is wrong, and a member of staff deciding.
 *
 * <p>The rule that makes the queue usable is that the same person cannot report the same plot twice while
 * their report is open. Without it one player fills the queue in a minute, and a queue that cannot be
 * worked through is a queue nobody opens.
 *
 * <p>Once a report has been decided they may report that plot again, because a build cleaned in March can
 * be wrong again in June. A plugin that refused the second report would stop working after its first month.
 *
 * <p>Nobody reports their own plot, and neither does anybody who builds on it. A report is a stranger
 * saying something is wrong; an owner who does not like their own build resets it.
 *
 * <p><b>And there is a wait between reports.</b> The one open report per plot rule stops somebody filling
 * the queue about one build; it does nothing about somebody walking down a road filing one report per
 * plot, which is the same queue full of the same person. It matters more here than it looks, because a
 * report found to be right pays its reporter: without the wait the queue is a wage.
 *
 * <p>The wait was read out of the file, carried in the rules, written about in the shipped comment, and
 * asked of nothing. An operator who changed it saw no change, which is the one kind of setting worse than
 * no setting at all.
 */
@NullMarked
public final class Reports {

    /**
     * What the operator has decided about reporting.
     *
     * @param maxLength how long a reason may be
     * @param forbidden the words they will not have, which nothing here ships
     * @param cooldown how long before the same person may file any report at all
     */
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

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** It is in the queue. */
        record Filed(Report report) implements Outcome {}

        /** It is decided, and whether the reporter is owed anything. */
        record Decided(Report report, boolean paysTheReporter) implements Outcome {}

        /** Nobody owns this plot, so there is nothing to report. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** They build here, so this is not theirs to report. */
        record TheirOwn(Plot plot) implements Outcome {}

        /** They already have an open report about this plot. */
        record AlreadyOpen(Report report) implements Outcome {}

        /** They filed one lately, about this plot or any other, and the wait has not passed. */
        record TooSoon(Duration left) implements Outcome {}

        /** More characters than the operator allows, and this is how many they do. */
        record TooLong(int limit) implements Outcome {}

        /** The words themselves are the problem. */
        record NotAllowed(String why) implements Outcome {}

        /** There is no report there to decide. */
        record NoSuchReport(PlotId id) implements Outcome {}

        /** It has been decided already. */
        record AlreadyDecided(Report report) implements Outcome {}

        /** The one deciding it is the one who filed it, and a report is decided by somebody else. */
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

    /** Say something is wrong with a build. */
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
        // The build, whichever square it was reported from, so one report stands for one build.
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

    /**
     * How long before they may file again, or nothing when they may now.
     *
     * <p>Zero turns it off, the same way the guestbook's does, because an operator who wants no wait
     * should not have to find a second switch. Measured from the last report they actually filed, so a
     * refused attempt costs them nothing: being told the reason was too long and then having to wait five
     * minutes to fix a typo is a plugin arguing with somebody who is trying to help.
     */
    private Optional<Duration> waitLeft(UUID reporter, Rules current, Instant now) {
        if (current.cooldown().isZero() || current.cooldown().isNegative()) {
            return Optional.empty();
        }
        return reports.lastFiledBy(reporter)
                .map(last -> current.cooldown().minus(Duration.between(last, now)))
                .filter(left -> !left.isNegative() && !left.isZero());
    }

    /**
     * Decide a report.
     *
     * <p>Once only. A report decided twice would pay its reporter twice, and the second decision would be
     * an argument between two members of staff that the queue has no way to show.
     */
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
            // A report that is right pays whoever filed it, so the person who filed it deciding it is the
            // person paying themselves: report a plot, call it valid, collect the reward, as often as the
            // wait between reports allows. Somebody else decides it, or nobody does.
            return new Outcome.YourOwnReport(held.get());
        }
        Report decided = held.get().decided(decision, staff, clock.instant());
        reports.save(decided);
        return new Outcome.Decided(decided, decision.paysTheReporter());
    }

    /** The queue, oldest first. */
    public List<Report> open() {
        return reports.open();
    }
}
