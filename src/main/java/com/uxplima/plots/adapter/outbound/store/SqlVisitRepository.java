package com.uxplima.plots.adapter.outbound.store;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.VisitRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

public final class SqlVisitRepository implements VisitRepository {

    private final StorageSettings storage;

    private final String selectAllSql;
    private final String deletePlotSql;
    private static final java.util.List<String> COLUMNS =
            java.util.List.of("world", "x", "z", "player_id", "visits", "last_at");

    private static final java.util.List<String> KEY = java.util.List.of("world", "x", "z", "player_id");

    private final Database database;
    private final com.uxplima.uxmlib.scheduler.Scheduler scheduler;
    private final Logger logger;

    private record Seen(int visits, Instant lastAt) {}

    private final Map<PlotId, Map<UUID, Seen>> loaded = new ConcurrentHashMap<>();

    public SqlVisitRepository(
            Database database,
            StorageSettings storage,
            com.uxplima.uxmlib.scheduler.Scheduler scheduler,
            Logger logger) {
        this.storage = Objects.requireNonNull(storage, "storage");
        this.selectAllSql = "SELECT world, x, z, player_id, visits, last_at FROM " + storage.table("visit");
        this.deletePlotSql = "DELETE FROM " + storage.table("visit") + " WHERE world = ? AND x = ? AND z = ?";
        this.database = Objects.requireNonNull(database, "database");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void load() {
        Map<PlotId, Map<UUID, Seen>> found = new LinkedHashMap<>();
        database.inTransaction(sql -> sql.query(selectAllSql, statement -> {}, row -> {
            PlotId plot = PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z"));
            found.computeIfAbsent(plot, key -> new LinkedHashMap<>())
                    .put(
                            UUID.fromString(row.getString("player_id")),
                            new Seen(row.getInt("visits"), Instant.ofEpochMilli(row.getLong("last_at"))));
            return plot;
        }));
        loaded.clear();
        found.forEach((plot, seen) -> loaded.put(plot, new ConcurrentHashMap<>(seen)));
    }

    public int size() {
        int count = 0;
        for (Map<UUID, Seen> seen : loaded.values()) {
            count += seen.size();
        }
        return count;
    }

    @Override
    public void record(PlotId plot, UUID visitor, Instant when) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(visitor, "visitor");
        Objects.requireNonNull(when, "when");
        Seen updated = loaded.computeIfAbsent(plot, key -> new ConcurrentHashMap<>())
                .compute(visitor, (key, before) -> new Seen(before == null ? 1 : before.visits() + 1, when));
        int visits = updated == null ? 1 : updated.visits();
        scheduler.async(() -> write(plot, visitor, visits, when));
    }

    @Override
    public java.util.List<Instant> lastVisitsTo(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return loaded.getOrDefault(plot, Map.of()).values().stream()
                .map(Seen::lastAt)
                .toList();
    }

    @Override
    public int visitorsOf(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return loaded.getOrDefault(plot, Map.of()).size();
    }

    @Override
    public Optional<Instant> lastVisit(PlotId plot, UUID visitor) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(visitor, "visitor");
        return Optional.ofNullable(loaded.getOrDefault(plot, Map.of()).get(visitor))
                .map(Seen::lastAt);
    }

    @Override
    public void forget(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        loaded.remove(plot);
        scheduler.async(() -> {
            try {
                database.inTransaction(sql -> sql.update(deletePlotSql, statement -> {
                    statement.setString(1, plot.world());
                    statement.setInt(2, plot.x());
                    statement.setInt(3, plot.z());
                }));
            } catch (RuntimeException unwritable) {
                logger.warn("event=visits_not_forgotten plot={}", plot, unwritable);
            }
        });
    }

    private void write(PlotId plot, UUID visitor, int visits, Instant when) {
        try {
            String upsert = database.dialect().upsert(storage.table("visit"), KEY, COLUMNS);
            database.inTransaction(sql -> sql.update(upsert, statement -> {
                statement.setString(1, plot.world());
                statement.setInt(2, plot.x());
                statement.setInt(3, plot.z());
                statement.setString(4, visitor.toString());
                statement.setInt(5, visits);
                statement.setLong(6, when.toEpochMilli());
            }));
        } catch (RuntimeException unwritable) {
            logger.warn("event=visit_not_written plot={} visitor={}", plot, visitor, unwritable);
        }
    }
}
