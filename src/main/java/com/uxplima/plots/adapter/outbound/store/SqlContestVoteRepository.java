package com.uxplima.plots.adapter.outbound.store;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.ContestVoteRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Stars;
import com.uxplima.plots.domain.contest.ContestVote;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

public final class SqlContestVoteRepository implements ContestVoteRepository {

    private final String selectAllSql;
    private final String deleteOneSql;
    private final String deleteEntrySql;
    private final String insertSql;

    private final Database database;
    private final Logger logger;

    private final Map<String, Map<PlotId, Map<UUID, ContestVote>>> loaded = new ConcurrentHashMap<>();

    public SqlContestVoteRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectAllSql = "SELECT contest, world, x, z, voter_id, category, stars, voted_at, is_jury FROM "
                + storage.table("vote");
        this.deleteOneSql = "DELETE FROM " + storage.table("vote")
                + " WHERE contest = ? AND world = ? AND x = ? AND z = ? AND voter_id = ?";
        this.deleteEntrySql =
                "DELETE FROM " + storage.table("vote") + " WHERE contest = ? AND world = ? AND x = ? AND z = ?";
        this.insertSql = "INSERT INTO " + storage.table("vote")
                + " (contest, world, x, z, voter_id, category, stars, voted_at, is_jury) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void load() {
        Map<String, Map<PlotId, Map<UUID, Map<String, Stars>>>> scores = new LinkedHashMap<>();
        Map<String, Map<PlotId, Map<UUID, Instant>>> when = new LinkedHashMap<>();
        Map<String, Map<PlotId, Map<UUID, Boolean>>> jury = new LinkedHashMap<>();

        database.inTransaction(sql -> sql.query(selectAllSql, statement -> {}, row -> {
            String contest = row.getString("contest");
            PlotId plot = PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z"));
            UUID voter = UUID.fromString(row.getString("voter_id"));
            Optional<Stars> stars = Stars.parse(row.getInt("stars"));
            if (stars.isEmpty()) {
                logger.warn("event=vote_out_of_range stars={} contest={}", row.getInt("stars"), contest);
                return contest;
            }
            scores.computeIfAbsent(contest, key -> new LinkedHashMap<>())
                    .computeIfAbsent(plot, key -> new LinkedHashMap<>())
                    .computeIfAbsent(voter, key -> new LinkedHashMap<>())
                    .put(row.getString("category"), stars.get());
            when.computeIfAbsent(contest, key -> new LinkedHashMap<>())
                    .computeIfAbsent(plot, key -> new LinkedHashMap<>())
                    .put(voter, Instant.ofEpochMilli(row.getLong("voted_at")));
            jury.computeIfAbsent(contest, key -> new LinkedHashMap<>())
                    .computeIfAbsent(plot, key -> new LinkedHashMap<>())
                    .put(voter, row.getInt("is_jury") != 0);
            return contest;
        }));

        loaded.clear();
        scores.forEach((contest, plots) -> plots.forEach((plot, voters) -> voters.forEach((voter, byCategory) -> {
            Instant cast = when.getOrDefault(contest, Map.of())
                    .getOrDefault(plot, Map.of())
                    .getOrDefault(voter, Instant.EPOCH);
            boolean judged = jury.getOrDefault(contest, Map.of())
                    .getOrDefault(plot, Map.of())
                    .getOrDefault(voter, Boolean.FALSE);
            loaded.computeIfAbsent(contest, key -> new ConcurrentHashMap<>())
                    .computeIfAbsent(plot, key -> new ConcurrentHashMap<>())
                    .put(voter, new ContestVote(contest, plot, voter, byCategory, cast, judged));
        })));
    }

    public int size() {
        int count = 0;
        for (Map<PlotId, Map<UUID, ContestVote>> plots : loaded.values()) {
            for (Map<UUID, ContestVote> voters : plots.values()) {
                count += voters.size();
            }
        }
        return count;
    }

    @Override
    public List<ContestVote> on(String contest, PlotId plot) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        return List.copyOf(loaded.getOrDefault(contest, Map.of())
                .getOrDefault(plot, Map.of())
                .values());
    }

    @Override
    public Optional<ContestVote> by(String contest, PlotId plot, UUID voter) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(voter, "voter");
        return Optional.ofNullable(loaded.getOrDefault(contest, Map.of())
                .getOrDefault(plot, Map.of())
                .get(voter));
    }

    @Override
    public List<ContestVote> castBy(UUID voter) {
        Objects.requireNonNull(voter, "voter");
        List<ContestVote> found = new ArrayList<>();
        loaded.values()
                .forEach(byPlot -> byPlot.values().forEach(byVoter -> {
                    ContestVote cast = byVoter.get(voter);
                    if (cast != null) {
                        found.add(cast);
                    }
                }));
        return List.copyOf(found);
    }

    @Override
    public List<PlotId> judgedBy(String contest, UUID voter) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(voter, "voter");
        List<PlotId> found = new ArrayList<>();
        loaded.getOrDefault(contest, Map.of()).forEach((plot, voters) -> {
            if (voters.containsKey(voter)) {
                found.add(plot);
            }
        });
        return List.copyOf(found);
    }

    @Override
    public void save(ContestVote vote) {
        Objects.requireNonNull(vote, "vote");
        database.inTransaction(sql -> {
            sql.update(deleteOneSql, statement -> {
                bind(statement, vote.contest(), vote.plot());
                statement.setString(5, vote.voter().toString());
            });
            vote.scores()
                    .forEach((category, stars) -> sql.update(insertSql, statement -> {
                        bind(statement, vote.contest(), vote.plot());
                        statement.setString(5, vote.voter().toString());
                        statement.setString(6, category);
                        statement.setInt(7, stars.value());
                        statement.setLong(8, vote.when().toEpochMilli());
                        statement.setInt(9, vote.jury() ? 1 : 0);
                    }));
        });
        loaded.computeIfAbsent(vote.contest(), key -> new ConcurrentHashMap<>())
                .computeIfAbsent(vote.plot(), key -> new ConcurrentHashMap<>())
                .put(vote.voter(), vote);
    }

    @Override
    public void forget(String contest, PlotId plot) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        database.inTransaction(sql -> sql.update(deleteEntrySql, statement -> bind(statement, contest, plot)));
        Map<PlotId, Map<UUID, ContestVote>> plots = loaded.get(contest);
        if (plots != null) {
            plots.remove(plot);
        }
    }

    private static void bind(PreparedStatement statement, String contest, PlotId plot) throws SQLException {
        statement.setString(1, contest);
        statement.setString(2, plot.world());
        statement.setInt(3, plot.x());
        statement.setInt(4, plot.z());
    }
}
