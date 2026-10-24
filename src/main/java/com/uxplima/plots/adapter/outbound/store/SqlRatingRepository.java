package com.uxplima.plots.adapter.outbound.store;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.RatingRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Rating;
import com.uxplima.plots.domain.Stars;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

/**
 * Keeps ratings in SQL, with all of them held in memory.
 *
 * <p>The same reasoning as the plots themselves. A gallery sorts every plot by its average and by how much
 * anybody has thought about it lately, and doing that from a database would be one query per sort per page
 * turn. Ratings are small: one row is a plot, a player, a number and a time, and a server with a hundred
 * thousand of them holds a few megabytes.
 *
 * <p>A write goes to the database first and to memory afterwards, like a claim. Losing somebody's opinion
 * on a crash is smaller than losing a claim and larger than losing a glow colour, and the port already says
 * every call is off a region thread, so the write costs nothing anybody can feel.
 */
public final class SqlRatingRepository implements RatingRepository {

    private final String selectAllSql;
    private final String deleteOneSql;
    private final String deletePlotSql;
    private final String insertSql;

    /** What a voter said part by part, when the operator asked for parts. */
    private final String selectPartsSql;

    private final String deletePartsSql;
    private final String deletePlotPartsSql;
    private final String insertPartSql;

    private final Database database;
    private final Logger logger;

    /** Every rating, by plot and then by voter, so both questions are a map lookup. */
    private final Map<PlotId, Map<UUID, Rating>> loaded = new ConcurrentHashMap<>();

    public SqlRatingRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectAllSql = "SELECT world, x, z, player_id, stars, rated_at FROM " + storage.table("rating");
        this.deleteOneSql =
                "DELETE FROM " + storage.table("rating") + " WHERE world = ? AND x = ? AND z = ? AND player_id = ?";
        this.deletePlotSql = "DELETE FROM " + storage.table("rating") + " WHERE world = ? AND x = ? AND z = ?";
        this.insertSql = "INSERT INTO " + storage.table("rating")
                + " (world, x, z, player_id, stars, rated_at) VALUES (?, ?, ?, ?, ?, ?)";
        this.selectPartsSql = "SELECT world, x, z, player_id, category, stars FROM " + storage.table("rating_category")
                + " ORDER BY world, x, z, player_id, position, category";
        this.deletePartsSql = "DELETE FROM " + storage.table("rating_category")
                + " WHERE world = ? AND x = ? AND z = ? AND player_id = ?";
        this.deletePlotPartsSql =
                "DELETE FROM " + storage.table("rating_category") + " WHERE world = ? AND x = ? AND z = ?";
        this.insertPartSql = "INSERT INTO " + storage.table("rating_category")
                + " (world, x, z, player_id, category, stars, position) VALUES (?, ?, ?, ?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Read every rating into memory. Called once, at boot, off the main thread. */
    public void load() {
        // The parts first, so each rating is built whole. A rating read now and given its parts later
        // would be a rating whose overall number disagreed with them for however long that took, and the
        // record refuses to exist in that state at all.
        Map<PlotId, Map<UUID, Map<String, Stars>>> parts = new LinkedHashMap<>();
        database.inTransaction(sql -> sql.query(selectPartsSql, statement -> {}, row -> {
            Optional<Stars> given = Stars.parse(row.getInt("stars"));
            if (given.isPresent()) {
                parts.computeIfAbsent(
                                PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z")),
                                key -> new LinkedHashMap<>())
                        .computeIfAbsent(UUID.fromString(row.getString("player_id")), key -> new LinkedHashMap<>())
                        .put(row.getString("category"), given.get());
            }
            return row.getString("world");
        }));
        Map<PlotId, Map<UUID, Rating>> found = new LinkedHashMap<>();
        database.inTransaction(sql -> sql.query(selectAllSql, statement -> {}, row -> {
            Optional<Rating> rating = ratingOf(row, parts);
            rating.ifPresent(one -> found.computeIfAbsent(one.plot(), key -> new LinkedHashMap<>())
                    .put(one.voter(), one));
            return row.getString("world");
        }));
        loaded.clear();
        found.forEach((plot, votes) -> loaded.put(plot, new ConcurrentHashMap<>(votes)));
    }

    /** How many ratings are held, which the doctor reports. */
    public int size() {
        int count = 0;
        for (Map<UUID, Rating> votes : loaded.values()) {
            count += votes.size();
        }
        return count;
    }

    @Override
    public Optional<Rating> find(PlotId plot, UUID voter) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(voter, "voter");
        return Optional.ofNullable(loaded.getOrDefault(plot, Map.of()).get(voter));
    }

    @Override
    public List<Rating> of(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return List.copyOf(loaded.getOrDefault(plot, Map.of()).values());
    }

    @Override
    public void save(Rating rating) {
        Objects.requireNonNull(rating, "rating");
        database.inTransaction(sql -> {
            sql.update(deleteOneSql, statement -> {
                bindId(statement, rating.plot());
                statement.setString(4, rating.voter().toString());
            });
            sql.update(insertSql, statement -> {
                bindId(statement, rating.plot());
                statement.setString(4, rating.voter().toString());
                statement.setInt(5, rating.stars().value());
                statement.setLong(6, rating.when().toEpochMilli());
            });
            // Their parts are rewritten whole. A voter who scored three categories and then re-scored two
            // has two, and an update that left the third behind would keep counting a number they took
            // back.
            sql.update(deletePartsSql, statement -> {
                bindId(statement, rating.plot());
                statement.setString(4, rating.voter().toString());
            });
            int position = 0;
            for (Map.Entry<String, Stars> part : rating.byCategory().entrySet()) {
                int at = position++;
                sql.update(insertPartSql, statement -> {
                    bindId(statement, rating.plot());
                    statement.setString(4, rating.voter().toString());
                    statement.setString(5, part.getKey());
                    statement.setInt(6, part.getValue().value());
                    statement.setInt(7, at);
                });
            }
        });
        loaded.computeIfAbsent(rating.plot(), key -> new ConcurrentHashMap<>()).put(rating.voter(), rating);
    }

    @Override
    public void forget(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        database.inTransaction(sql -> {
            sql.update(deletePlotSql, statement -> bindId(statement, plot));
            sql.update(deletePlotPartsSql, statement -> bindId(statement, plot));
        });
        loaded.remove(plot);
    }

    private static void bindId(java.sql.PreparedStatement statement, PlotId plot) throws SQLException {
        statement.setString(1, plot.world());
        statement.setInt(2, plot.x());
        statement.setInt(3, plot.z());
    }

    /**
     * One row as a rating, or empty when the row cannot be one.
     *
     * <p>A number outside one to five is dropped rather than thrown over. A row written by hand, or by a
     * release that allowed a wider range, must not stop a server from starting.
     */
    private Optional<Rating> ratingOf(ResultSet row, Map<PlotId, Map<UUID, Map<String, Stars>>> parts)
            throws SQLException {
        Optional<Stars> stars = Stars.parse(row.getInt("stars"));
        if (stars.isEmpty()) {
            logger.warn("event=rating_out_of_range stars={} world={}", row.getInt("stars"), row.getString("world"));
            return Optional.empty();
        }
        PlotId plot = PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z"));
        UUID voter = UUID.fromString(row.getString("player_id"));
        Instant when = Instant.ofEpochMilli(row.getLong("rated_at"));
        Map<String, Stars> theirs = parts.getOrDefault(plot, Map.of()).getOrDefault(voter, Map.of());
        // Built from the parts when there are any, so the overall number is worked out here rather than
        // trusted off the row: a row edited by hand would otherwise put one number in the gallery and
        // another on the plot, and nothing would ever say so.
        return Optional.of(
                theirs.isEmpty()
                        ? Rating.plain(plot, voter, stars.get(), when)
                        : Rating.scored(plot, voter, theirs, when));
    }
}
