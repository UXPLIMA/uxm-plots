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

import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

/**
 * Keeps contest entries in SQL, with all of them held in memory.
 *
 * <p>The same reasoning as everything else here, plus one of its own: the protection layer asks whether a
 * plot is entered in a running contest on every block event, because an entry freezes while people vote on
 * it. That question has to be a map read or it is a query on the thread a block break arrives on.
 *
 * <p>A write goes to the database first and to memory afterwards. An entry is a claim on a place in a
 * contest that pays out, so the memory copy being ahead of the disk is not acceptable.
 *
 * <p>An entry is written whole: the row and its builders, deleted and put back. A team gains and loses
 * people while the contest is open, and working out which rows moved is three shapes that can disagree
 * with the value they came from.
 */
public final class SqlContestEntryRepository implements ContestEntryRepository {

    private final String selectEntriesSql;
    private final String selectBuildersSql;
    private final String deleteEntrySql;
    private final String deleteBuildersSql;
    private final String deleteContestEntriesSql;
    private final String deleteContestBuildersSql;
    private final String insertEntrySql;
    private final String insertBuilderSql;

    private final Database database;
    private final Logger logger;

    /** Every entry, by contest and then by plot, so both questions are a map lookup. */
    private final Map<String, Map<PlotId, ContestEntry>> loaded = new ConcurrentHashMap<>();

    public SqlContestEntryRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectEntriesSql =
                "SELECT contest, world, x, z, team_name, entrant_id, entered_at FROM " + storage.table("entry");
        this.selectBuildersSql = "SELECT contest, world, x, z, player_id FROM " + storage.table("entry_builder");
        this.deleteEntrySql =
                "DELETE FROM " + storage.table("entry") + " WHERE contest = ? AND world = ? AND x = ? AND z = ?";
        this.deleteBuildersSql = "DELETE FROM " + storage.table("entry_builder")
                + " WHERE contest = ? AND world = ? AND x = ? AND z = ?";
        this.deleteContestEntriesSql = "DELETE FROM " + storage.table("entry") + " WHERE contest = ?";
        this.deleteContestBuildersSql = "DELETE FROM " + storage.table("entry_builder") + " WHERE contest = ?";
        this.insertEntrySql = "INSERT INTO " + storage.table("entry")
                + " (contest, world, x, z, team_name, entrant_id, entered_at) VALUES (?, ?, ?, ?, ?, ?, ?)";
        this.insertBuilderSql = "INSERT INTO " + storage.table("entry_builder")
                + " (contest, world, x, z, player_id) VALUES (?, ?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Read every entry into memory. Called once, at boot, off the main thread. */
    public void load() {
        Map<String, Map<PlotId, Instant>> when = new LinkedHashMap<>();
        Map<String, Map<PlotId, String>> teams = new LinkedHashMap<>();
        Map<String, Map<PlotId, UUID>> entrants = new LinkedHashMap<>();
        Map<String, Map<PlotId, Set<UUID>>> builders = new LinkedHashMap<>();

        database.inTransaction(sql -> {
            sql.query(selectEntriesSql, statement -> {}, row -> {
                String contest = row.getString("contest");
                PlotId plot = PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z"));
                when.computeIfAbsent(contest, key -> new LinkedHashMap<>())
                        .put(plot, Instant.ofEpochMilli(row.getLong("entered_at")));
                String team = row.getString("team_name");
                if (team != null && !team.isBlank()) {
                    teams.computeIfAbsent(contest, key -> new LinkedHashMap<>()).put(plot, team);
                }
                // Null on every row written before the column existed. Left null rather than guessed at,
                // and the end of a contest falls back to the old rule for those.
                String entrant = row.getString("entrant_id");
                if (entrant != null && !entrant.isBlank()) {
                    entrants.computeIfAbsent(contest, key -> new LinkedHashMap<>())
                            .put(plot, UUID.fromString(entrant));
                }
                return contest;
            });
            sql.query(selectBuildersSql, statement -> {}, row -> {
                String contest = row.getString("contest");
                PlotId plot = PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z"));
                builders.computeIfAbsent(contest, key -> new LinkedHashMap<>())
                        .computeIfAbsent(plot, key -> new LinkedHashSet<>())
                        .add(UUID.fromString(row.getString("player_id")));
                return contest;
            });
        });

        loaded.clear();
        when.forEach((contest, plots) -> plots.forEach((plot, entered) -> {
            Set<UUID> behind = builders.getOrDefault(contest, Map.of()).getOrDefault(plot, Set.of());
            if (behind.isEmpty()) {
                // A row whose builders are gone is an entry with nobody behind it, which is not an entry.
                // Dropped rather than thrown over: a half written pair of rows must not stop a server.
                logger.warn("event=entry_without_builders contest={} plot={}", contest, plot);
                return;
            }
            loaded.computeIfAbsent(contest, key -> new ConcurrentHashMap<>())
                    .put(
                            plot,
                            new ContestEntry(
                                    contest,
                                    plot,
                                    behind,
                                    teams.getOrDefault(contest, Map.of()).get(plot),
                                    entrants.getOrDefault(contest, Map.of()).get(plot),
                                    entered));
        }));
    }

    /** How many entries are held, which the doctor reports. */
    public int size() {
        int count = 0;
        for (Map<PlotId, ContestEntry> entries : loaded.values()) {
            count += entries.size();
        }
        return count;
    }

    @Override
    public List<ContestEntry> of(String contest) {
        Objects.requireNonNull(contest, "contest");
        List<ContestEntry> held =
                new ArrayList<>(loaded.getOrDefault(contest, Map.of()).values());
        held.sort(Comparator.comparing(ContestEntry::enteredAt)
                .thenComparing(entry -> entry.plot().toString()));
        return List.copyOf(held);
    }

    @Override
    public Optional<ContestEntry> entryOf(String contest, UUID player) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(player, "player");
        return loaded.getOrDefault(contest, Map.of()).values().stream()
                .filter(entry -> entry.isBuiltBy(player))
                .findFirst();
    }

    @Override
    public Optional<ContestEntry> entryOn(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        for (Map<PlotId, ContestEntry> entries : loaded.values()) {
            ContestEntry entry = entries.get(plot);
            if (entry != null) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }

    @Override
    public void save(ContestEntry entry) {
        Objects.requireNonNull(entry, "entry");
        database.inTransaction(sql -> {
            sql.update(deleteBuildersSql, statement -> bind(statement, entry.contest(), entry.plot()));
            sql.update(deleteEntrySql, statement -> bind(statement, entry.contest(), entry.plot()));
            sql.update(insertEntrySql, statement -> {
                bind(statement, entry.contest(), entry.plot());
                statement.setString(5, entry.team().orElse(null));
                statement.setString(
                        6, entry.entrant() == null ? null : entry.entrant().toString());
                statement.setLong(7, entry.enteredAt().toEpochMilli());
            });
            for (UUID builder : entry.builders()) {
                sql.update(insertBuilderSql, statement -> {
                    bind(statement, entry.contest(), entry.plot());
                    statement.setString(5, builder.toString());
                });
            }
        });
        loaded.computeIfAbsent(entry.contest(), key -> new ConcurrentHashMap<>())
                .put(entry.plot(), entry);
    }

    @Override
    public void forget(String contest) {
        Objects.requireNonNull(contest, "contest");
        database.inTransaction(sql -> {
            sql.update(deleteContestBuildersSql, statement -> statement.setString(1, contest));
            sql.update(deleteContestEntriesSql, statement -> statement.setString(1, contest));
        });
        loaded.remove(contest);
    }

    @Override
    public void remove(String contest, PlotId plot) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        database.inTransaction(sql -> {
            sql.update(deleteBuildersSql, statement -> bind(statement, contest, plot));
            sql.update(deleteEntrySql, statement -> bind(statement, contest, plot));
        });
        Map<PlotId, ContestEntry> entries = loaded.get(contest);
        if (entries != null) {
            entries.remove(plot);
        }
    }

    private static void bind(PreparedStatement statement, String contest, PlotId plot) throws SQLException {
        statement.setString(1, contest);
        statement.setString(2, plot.world());
        statement.setInt(3, plot.x());
        statement.setInt(4, plot.z());
    }
}
