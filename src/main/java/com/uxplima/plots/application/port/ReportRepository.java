package com.uxplima.plots.application.port;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.report.Report;
import org.jspecify.annotations.NullMarked;

/** What players have said is wrong with a build. */
@NullMarked
public interface ReportRepository {

    /** Every report nobody has decided yet, oldest first, which is the order staff work through. */
    List<Report> open();

    /** The open report this person has already filed about this plot, when they have. */
    Optional<Report> openBy(PlotId plot, UUID reporter);

    /**
     * When this person last filed a report about anything, when they ever have.
     *
     * <p>About anything, and whether or not it has been decided, because the wait between reports is
     * about the person and not about a plot. One who is turned away from a plot they already reported
     * and files about the next plot along is the case it exists for.
     */
    Optional<Instant> lastFiledBy(UUID reporter);

    /** One report, named by the plot, who filed it and when. */
    Optional<Report> find(PlotId plot, UUID reporter, Instant filedAt);

    /** Write a report, whether it is new or decided. */
    void save(Report report);

    /** Take every report about a plot away, which abandoning one does. */
    void forget(PlotId plot);
}
