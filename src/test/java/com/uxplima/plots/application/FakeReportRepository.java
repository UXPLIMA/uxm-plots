package com.uxplima.plots.application;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.ReportRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.report.Report;

/** Reports in a list, oldest first when the queue is read, the way the real one orders them. */
final class FakeReportRepository implements ReportRepository {

    private final List<Report> rows = new ArrayList<>();

    @Override
    public List<Report> open() {
        List<Report> found = new ArrayList<>(
                rows.stream().filter(report -> report.state().isOpen()).toList());
        found.sort(Comparator.comparing(Report::filedAt));
        return List.copyOf(found);
    }

    @Override
    public Optional<Report> openBy(PlotId plot, UUID reporter) {
        return rows.stream()
                .filter(report -> report.plot().equals(plot)
                        && report.reporter().equals(reporter)
                        && report.state().isOpen())
                .findFirst();
    }

    @Override
    public Optional<Instant> lastFiledBy(UUID reporter) {
        return rows.stream()
                .filter(report -> report.reporter().equals(reporter))
                .map(Report::filedAt)
                .max(Comparator.naturalOrder());
    }

    @Override
    public Optional<Report> find(PlotId plot, UUID reporter, Instant filedAt) {
        return rows.stream()
                .filter(report -> report.plot().equals(plot) && report.is(reporter, filedAt))
                .findFirst();
    }

    @Override
    public void save(Report report) {
        rows.removeIf(other -> other.plot().equals(report.plot()) && other.is(report.reporter(), report.filedAt()));
        rows.add(report);
    }

    @Override
    public void forget(PlotId plot) {
        rows.removeIf(report -> report.plot().equals(plot));
    }

    /** How many are held altogether, decided ones too. */
    int size() {
        return rows.size();
    }
}
