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
import org.slf4j.Logger;

/**
 * Keeps the archive in SQL, with all of it held in memory.
 *
 * <p>Written once per contest place, ever, and read by a menu somebody opens. Small in every direction: a
 * server that has run a contest a week for five years holds about a thousand rows.
 *
 * <p>There is no delete and there is no update. A row that is already here is left exactly as it is, even
 * when the same contest and place is offered again, because the second offer is a server that was
 * restarted in the middle of archiving rather than a correction. Nothing in this class can lose a build.
 */
public final class SqlArchiveRepository implements ArchiveRepository {

    private static final String ARCHIVE = "uxmplots_archive";
    private static final String BUILDER = "uxmplots_archive_builder";

    private static final String SELECT_ARCHIVE = "SELECT contest, place, contest_name, world, x, z, team_name,"
            + " score, archived_at, file FROM " + ARCHIVE;
    private static final String SELECT_BUILDERS = "SELECT contest, place, player_id FROM " + BUILDER;
    private static final String INSERT_ARCHIVE = "INSERT INTO " + ARCHIVE
            + " (contest, place, contest_name, world, x, z, team_name, score, archived_at, file)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
    private static final String INSERT_BUILDER =
            "INSERT INTO " + BUILDER + " (contest, place, player_id) VALUES (?, ?, ?)";

    private final Database database;
    private final Logger logger;

    /** Everything kept, by contest, in place order. */
    private final Map<String, List<ArchivedBuild>> loaded = new ConcurrentHashMap<>();

    public SqlArchiveRepository(Database database, Logger logger) {
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Read the whole archive into memory. Called once, at boot, off the main thread. */
    public void load() {
        Map<String, Map<Integer, Set<UUID>>> builders = new LinkedHashMap<>();
        Map<String, List<ArchivedBuild>> found = new LinkedHashMap<>();

        database.inTransaction(sql -> {
            sql.query(SELECT_BUILDERS, statement -> {}, row -> {
                builders.computeIfAbsent(row.getString("contest"), key -> new LinkedHashMap<>())
                        .computeIfAbsent(row.getInt("place"), key -> new LinkedHashSet<>())
                        .add(UUID.fromString(row.getString("player_id")));
                return row.getString("contest");
            });
            sql.query(SELECT_ARCHIVE, statement -> {}, row -> {
                String contest = row.getString("contest");
                int place = row.getInt("place");
                Set<UUID> behind = builders.getOrDefault(contest, Map.of()).getOrDefault(place, Set.of());
                if (behind.isEmpty()) {
                    // A kept build with nobody behind it is a half written pair of rows. Dropped rather than
                    // thrown over: it costs one line of a hall of fame, and it must not cost a boot.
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
                                scoreOf(row.getString("score")),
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

    /** How many builds are kept, which the doctor reports. */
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

    /** What one contest kept, best place first. Private since nothing outside asks it. */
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
            // Already kept. Left exactly as it is, because a second offer is a server that was restarted in
            // the middle of archiving and not a correction. Nothing here overwrites a build.
            return;
        }
        database.inTransaction(sql -> {
            sql.update(INSERT_ARCHIVE, statement -> {
                statement.setString(1, build.contest());
                statement.setInt(2, build.place());
                statement.setString(3, build.contestName());
                statement.setString(4, build.plot().world());
                statement.setInt(5, build.plot().x());
                statement.setInt(6, build.plot().z());
                statement.setString(7, build.teamName());
                statement.setString(8, String.valueOf(build.score()));
                statement.setLong(9, build.archivedAt().toEpochMilli());
                statement.setString(10, build.file());
            });
            for (UUID builder : build.builders()) {
                sql.update(INSERT_BUILDER, statement -> bind(statement, build, builder));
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

    /** A score off a row, or nothing when the text is not a number. */
    private double scoreOf(String written) {
        try {
            return Double.parseDouble(written);
        } catch (NumberFormatException notANumber) {
            logger.warn("event=archive_score_unreadable value={}", written);
            return 0.0d;
        }
    }
}
