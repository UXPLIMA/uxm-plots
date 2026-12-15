package com.uxplima.plots.adapter.outbound.store;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import com.uxplima.plots.application.port.ReportRepository;
import com.uxplima.plots.domain.NoteText;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.report.Report;
import com.uxplima.plots.domain.report.ReportState;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

public final class SqlReportRepository implements ReportRepository {

    private final String selectAllSql;
    private final String deleteOneSql;
    private final String deletePlotSql;
    private final String insertSql;

    private static final int REASON_COLUMN = 256;

    private static final List<String> NOTHING_FORBIDDEN = List.of();

    private final Database database;
    private final Logger logger;

    private final List<Report> loaded = new CopyOnWriteArrayList<>();

    public SqlReportRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectAllSql = "SELECT world, x, z, reporter_id, filed_at, reason, state,"
                + " decided_by, decided_at FROM " + storage.table("report");
        this.deleteOneSql = "DELETE FROM " + storage.table("report")
                + " WHERE world = ? AND x = ? AND z = ? AND reporter_id = ? AND filed_at = ?";
        this.deletePlotSql = "DELETE FROM " + storage.table("report") + " WHERE world = ? AND x = ? AND z = ?";
        this.insertSql = "INSERT INTO " + storage.table("report")
                + " (world, x, z, reporter_id, filed_at, reason, state, decided_by, decided_at)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void load() {
        List<Report> found = new ArrayList<>();
        database.inTransaction(sql -> sql.query(selectAllSql, statement -> {}, row -> {
            reportOf(row).ifPresent(found::add);
            return row.getString("world");
        }));
        loaded.clear();
        loaded.addAll(found);
    }

    public int size() {
        return loaded.size();
    }

    public int openCount() {
        return open().size();
    }

    @Override
    public List<Report> open() {
        List<Report> found = new ArrayList<>(
                loaded.stream().filter(report -> report.state().isOpen()).toList());
        found.sort(Comparator.comparing(Report::filedAt));
        return List.copyOf(found);
    }

    @Override
    public Optional<Report> openBy(PlotId plot, UUID reporter) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(reporter, "reporter");
        return loaded.stream()
                .filter(report -> report.plot().equals(plot)
                        && report.reporter().equals(reporter)
                        && report.state().isOpen())
                .findFirst();
    }

    @Override
    public Optional<Instant> lastFiledBy(UUID reporter) {
        Objects.requireNonNull(reporter, "reporter");
        return loaded.stream()
                .filter(report -> report.reporter().equals(reporter))
                .map(Report::filedAt)
                .max(Comparator.naturalOrder());
    }

    @Override
    public Optional<Report> find(PlotId plot, UUID reporter, Instant filedAt) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(reporter, "reporter");
        Objects.requireNonNull(filedAt, "filedAt");
        return loaded.stream()
                .filter(report -> report.plot().equals(plot) && report.is(reporter, filedAt))
                .findFirst();
    }

    @Override
    public void save(Report report) {
        Objects.requireNonNull(report, "report");
        database.inTransaction(sql -> {
            sql.update(deleteOneSql, statement -> bindOne(statement, report));
            sql.update(insertSql, statement -> {
                bindOne(statement, report);
                statement.setString(6, cut(report.reason().value()));
                statement.setString(7, report.state().id());
                statement.setString(8, report.decider().map(UUID::toString).orElse(null));
                Optional<Instant> decided = report.decidedOn();
                if (decided.isPresent()) {
                    statement.setLong(9, decided.get().toEpochMilli());
                } else {
                    statement.setNull(9, java.sql.Types.BIGINT);
                }
            });
        });
        loaded.removeIf(other -> other.plot().equals(report.plot()) && other.is(report.reporter(), report.filedAt()));
        loaded.add(report);
    }

    @Override
    public void forget(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        database.inTransaction(sql -> sql.update(deletePlotSql, statement -> {
            statement.setString(1, plot.world());
            statement.setInt(2, plot.x());
            statement.setInt(3, plot.z());
        }));
        loaded.removeIf(report -> report.plot().equals(plot));
    }

    private static void bindOne(PreparedStatement statement, Report report) throws SQLException {
        statement.setString(1, report.plot().world());
        statement.setInt(2, report.plot().x());
        statement.setInt(3, report.plot().z());
        statement.setString(4, report.reporter().toString());
        statement.setLong(5, report.filedAt().toEpochMilli());
    }

    private static String cut(String written) {
        return written.length() <= REASON_COLUMN ? written : written.substring(0, REASON_COLUMN);
    }

    private Optional<Report> reportOf(ResultSet row) throws SQLException {
        String world = row.getString("world");
        Optional<ReportState> state = ReportState.parse(row.getString("state"));
        if (state.isEmpty()) {
            logger.warn("event=report_unreadable reason=state value={}", row.getString("state"));
            return Optional.empty();
        }
        try {
            @Nullable String decidedBy = row.getString("decided_by");
            long decidedAt = row.getLong("decided_at");
            return Optional.of(new Report(
                    PlotId.of(world, row.getInt("x"), row.getInt("z")),
                    UUID.fromString(row.getString("reporter_id")),
                    NoteText.of(row.getString("reason"), REASON_COLUMN, NOTHING_FORBIDDEN),
                    Instant.ofEpochMilli(row.getLong("filed_at")),
                    state.get(),
                    decidedBy == null ? null : UUID.fromString(decidedBy),
                    row.wasNull() || decidedBy == null ? null : Instant.ofEpochMilli(decidedAt)));
        } catch (IllegalArgumentException unreadable) {
            logger.warn("event=report_unreadable world={} reason={}", world, unreadable.getMessage());
            return Optional.empty();
        }
    }
}
