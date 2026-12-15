package com.uxplima.plots.adapter.outbound.store;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.ArchiveRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

public final class SqlArchiveRepository implements ArchiveRepository {

    private final String selectArchiveSql;
    private final String selectBuildersSql;
    private final String insertArchiveSql;
    private final String insertBuilderSql;

    private final Database database;
    private final Logger logger;

    private final Map<String, List<ArchivedBuild>> loaded = new ConcurrentHashMap<>();

    public SqlArchiveRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectArchiveSql = "SELECT contest, place, contest_name, world, x, z, team_name,"
                + " score, archived_at, file FROM " + storage.table("archive");
        this.selectBuildersSql = "SELECT contest, place, player_id FROM " + storage.table("archive_builder");
        this.insertArchiveSql = "INSERT INTO " + storage.table("archive")
                + " (contest, place, contest_name, world, x, z, team_name, score, archived_at, file)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        this.insertBuilderSql =
                "INSERT INTO " + storage.table("archive_builder") + " (contest, place, player_id) VALUES (?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void load() {
        Map<String, Map<Integer, Set<UUID>>> builders = new LinkedHashMap<>();
        Map<String, List<ArchivedBuild>> found = new LinkedHashMap<>();

        database.inTransaction(sql -> {
            sql.query(selectBuildersSql, statement -> {}, row -> {
                builders.computeIfAbsent(row.getString("contest"), key -> new LinkedHashMap<>())
                        .computeIfAbsent(row.getInt("place"), key -> new LinkedHashSet<>())
                        .add(UUID.fromString(row.getString("player_id")));
                return row.getString("contest");
            });
            sql.query(selectArchiveSql, statement -> {}, row -> {
                String contest = row.getString("contest");
                int place = row.getInt("place");
                Set<UUID> behind = builders.getOrDefault(contest, Map.of()).getOrDefault(place, Set.of());
                if (behind.isEmpty()) {
                    logger.warn("event=archive_without_builders contest={} place={}", contest, place);
                    return contest;
                }
                found.computeIfAbsent(contest, key -> new ArrayList<>())
                        .add(new ArchivedBuild(
                                contest,
                                row.getString("contest_name"),
                                place,
                                PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z")),
                                behind,
                                row.getString("team_name"),
                                row.getDouble("score"),
                                Instant.ofEpochMilli(row.getLong("archived_at")),
                                row.getString("file")));
                return contest;
            });
        });

        loaded.clear();
        found.forEach((contest, places) -> {
            places.sort(Comparator.comparingInt(ArchivedBuild::place));
            loaded.put(contest, List.copyOf(places));
        });
    }

    public int size() {
        int count = 0;
        for (List<ArchivedBuild> places : loaded.values()) {
            count += places.size();
        }
        return count;
    }

    @Override
    public List<ArchivedBuild> all() {
        List<ArchivedBuild> found = new ArrayList<>();
        for (List<ArchivedBuild> places : loaded.values()) {
            found.addAll(places);
        }
        found.sort(Comparator.comparing(ArchivedBuild::archivedAt).reversed().thenComparingInt(ArchivedBuild::place));
        return List.copyOf(found);
    }

    private List<ArchivedBuild> of(String contest) {
        Objects.requireNonNull(contest, "contest");
        return loaded.getOrDefault(contest, List.of());
    }

    @Override
    public Optional<ArchivedBuild> at(String contest, int place) {
        Objects.requireNonNull(contest, "contest");
        return of(contest).stream().filter(kept -> kept.place() == place).findFirst();
    }

    @Override
    public void keep(ArchivedBuild build) {
        Objects.requireNonNull(build, "build");
        if (at(build.contest(), build.place()).isPresent()) {
            return;
        }
        database.inTransaction(sql -> {
            sql.update(insertArchiveSql, statement -> {
                statement.setString(1, build.contest());
                statement.setInt(2, build.place());
                statement.setString(3, build.contestName());
                statement.setString(4, build.plot().world());
                statement.setInt(5, build.plot().x());
                statement.setInt(6, build.plot().z());
                statement.setString(7, build.teamName());
                statement.setDouble(8, build.score());
                statement.setLong(9, build.archivedAt().toEpochMilli());
                statement.setString(10, build.file());
            });
            for (UUID builder : build.builders()) {
                sql.update(insertBuilderSql, statement -> bind(statement, build, builder));
            }
        });
        List<ArchivedBuild> places = new ArrayList<>(of(build.contest()));
        places.add(build);
        places.sort(Comparator.comparingInt(ArchivedBuild::place));
        loaded.put(build.contest(), List.copyOf(places));
    }

    private static void bind(PreparedStatement statement, ArchivedBuild build, UUID builder) throws SQLException {
        statement.setString(1, build.contest());
        statement.setInt(2, build.place());
        statement.setString(3, builder.toString());
    }
}
