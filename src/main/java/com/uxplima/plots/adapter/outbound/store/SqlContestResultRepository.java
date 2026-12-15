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

import com.uxplima.plots.application.port.ContestResultRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestResult;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

public final class SqlContestResultRepository implements ContestResultRepository {

    private final String selectResultsSql;

    private final String selectBuildersSql;
    private final String insertResultSql;
    private final String insertBuilderSql;

    private final Database database;
    private final Logger logger;

    private final Map<String, List<ContestResult>> loaded = new ConcurrentHashMap<>();

    public SqlContestResultRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectResultsSql = "SELECT contest, place, world, x, z, team_name, score, votes, closed_at FROM "
                + storage.table("contest_result");
        this.selectBuildersSql =
                "SELECT contest, closed_at, place, player_id FROM " + storage.table("contest_result_builder");
        this.insertResultSql = "INSERT INTO " + storage.table("contest_result")
                + " (contest, place, world, x, z, team_name, score, votes, closed_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        this.insertBuilderSql = "INSERT INTO " + storage.table("contest_result_builder")
                + " (contest, closed_at, place, player_id) VALUES (?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void load() {
        Map<String, Set<UUID>> builders = new LinkedHashMap<>();
        Map<String, List<ContestResult>> found = new LinkedHashMap<>();

        database.inTransaction(sql -> {
            sql.query(selectBuildersSql, statement -> {}, row -> {
                builders.computeIfAbsent(
                                placeOf(row.getString("contest"), row.getLong("closed_at"), row.getInt("place")),
                                key -> new LinkedHashSet<>())
                        .add(UUID.fromString(row.getString("player_id")));
                return row.getString("contest");
            });
            sql.query(selectResultsSql, statement -> {}, row -> {
                String contest = row.getString("contest");
                int place = row.getInt("place");
                Set<UUID> behind = builders.getOrDefault(placeOf(contest, row.getLong("closed_at"), place), Set.of());
                if (behind.isEmpty()) {
                    logger.warn("event=result_without_builders contest={} place={}", contest, place);
                    return contest;
                }
                found.computeIfAbsent(contest, key -> new ArrayList<>())
                        .add(new ContestResult(
                                contest,
                                place,
                                PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z")),
                                behind,
                                row.getString("team_name"),
                                scoreOf(row.getString("score")),
                                row.getInt("votes"),
                                Instant.ofEpochMilli(row.getLong("closed_at"))));
                return contest;
            });
        });

        loaded.clear();
        found.forEach((contest, places) -> {
            places.sort(IN_ORDER);
            loaded.put(contest, List.copyOf(places));
        });
    }

    public int size() {
        int count = 0;
        for (List<ContestResult> places : loaded.values()) {
            count += places.size();
        }
        return count;
    }

    @Override
    public List<ContestResult> of(String contest) {
        Objects.requireNonNull(contest, "contest");
        return loaded.getOrDefault(contest, List.of());
    }

    @Override
    public boolean settled(String contest, java.time.Instant since) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(since, "since");
        return of(contest).stream().anyMatch(result -> !result.closedAt().isBefore(since));
    }

    public List<ContestResult> wonBy(UUID player) {
        Objects.requireNonNull(player, "player");
        List<ContestResult> found = new ArrayList<>();
        for (List<ContestResult> places : loaded.values()) {
            for (ContestResult result : places) {
                if (result.builders().contains(player)) {
                    found.add(result);
                }
            }
        }
        found.sort(Comparator.comparing(ContestResult::closedAt).reversed());
        return List.copyOf(found);
    }

    @Override
    public List<ContestResult> placesOf(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        List<ContestResult> found = new ArrayList<>();
        for (List<ContestResult> places : loaded.values()) {
            for (ContestResult result : places) {
                if (result.plot().equals(plot)) {
                    found.add(result);
                }
            }
        }
        return List.copyOf(found);
    }

    @Override
    public Optional<ContestResult> honourOf(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        ContestResult best = null;
        for (List<ContestResult> places : loaded.values()) {
            for (ContestResult result : places) {
                if (!result.plot().equals(plot)) {
                    continue;
                }
                if (best == null
                        || result.place() < best.place()
                        || (result.place() == best.place() && result.closedAt().isAfter(best.closedAt()))) {
                    best = result;
                }
            }
        }
        return Optional.ofNullable(best);
    }

    @Override
    public void save(List<ContestResult> places) {
        Objects.requireNonNull(places, "places");
        if (places.isEmpty()) {
            return;
        }
        String contest = places.get(0).contest();
        database.inTransaction(sql -> {
            for (ContestResult result : places) {
                sql.update(insertResultSql, statement -> {
                    statement.setString(1, result.contest());
                    statement.setInt(2, result.place());
                    statement.setString(3, result.plot().world());
                    statement.setInt(4, result.plot().x());
                    statement.setInt(5, result.plot().z());
                    statement.setString(6, result.team().orElse(null));
                    statement.setString(7, String.valueOf(result.score()));
                    statement.setInt(8, result.votes());
                    statement.setLong(9, result.closedAt().toEpochMilli());
                });
                for (UUID builder : result.builders()) {
                    sql.update(insertBuilderSql, statement -> bind(statement, result, builder));
                }
            }
        });
        loaded.compute(contest, (key, held) -> {
            List<ContestResult> all = new ArrayList<>(held == null ? List.of() : held);
            all.addAll(places);
            all.sort(IN_ORDER);
            return List.copyOf(all);
        });
    }

    private static final Comparator<ContestResult> IN_ORDER =
            Comparator.comparing(ContestResult::closedAt).thenComparingInt(ContestResult::place);

    private static String placeOf(String contest, long closedAt, int place) {
        return contest + "|" + closedAt + "|" + place;
    }

    private static void bind(PreparedStatement statement, ContestResult result, UUID builder) throws SQLException {
        statement.setString(1, result.contest());
        statement.setLong(2, result.closedAt().toEpochMilli());
        statement.setInt(3, result.place());
        statement.setString(4, builder.toString());
    }

    private double scoreOf(String written) {
        try {
            return Double.parseDouble(written);
        } catch (NumberFormatException notANumber) {
            logger.warn("event=result_score_unreadable value={}", written);
            return 0.0d;
        }
    }
}
