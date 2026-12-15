package com.uxplima.plots.application.port;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.report.Report;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface ReportRepository {

    List<Report> open();

    Optional<Report> openBy(PlotId plot, UUID reporter);

    Optional<Instant> lastFiledBy(UUID reporter);

    Optional<Report> find(PlotId plot, UUID reporter, Instant filedAt);

    void save(Report report);

    void forget(PlotId plot);
}
