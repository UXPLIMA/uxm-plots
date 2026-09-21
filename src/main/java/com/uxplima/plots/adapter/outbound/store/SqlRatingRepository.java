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

    private static final String TABLE = "uxmplots_rating";

    private static final String SELECT_ALL = "SELECT world, x, z, player_id, stars, rated_at FROM " + TABLE;
    private static final String DELETE_ONE =
            "DELETE FROM " + TABLE + " WHERE world = ? AND x = ? AND z = ? AND player_id = ?";
    private static final String DELETE_PLOT = "DELETE FROM " + TABLE + " WHERE world = ? AND x = ? AND z = ?";
    private static final String INSERT =
            "INSERT INTO " + TABLE + " (world, x, z, player_id, stars, rated_at) VALUES (?, ?, ?, ?, ?, ?)";

    private final Database database;
    private final Logger logger;

    /** Every rating, by plot and then by voter, so both questions are a map lookup. */
    private final Map<PlotId, Map<UUID, Rating>> loaded = new ConcurrentHashMap<>();

    public SqlRatingRepository(Database database, Logger logger) {
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Read every rating into memory. Called once, at boot, off the main thread. */
    public void load() {
        Map<PlotId, Map<UUID, Rating>> found = new LinkedHashMap<>();
        database.inTransaction(sql -> sql.query(SELECT_ALL, statement -> {}, row -> {
            Optional<Rating> rating = ratingOf(row);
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
            sql.update(DELETE_ONE, statement -> {
                bindId(statement, rating.plot());
                statement.setString(4, rating.voter().toString());
            });
            sql.update(INSERT, statement -> {
                bindId(statement, rating.plot());
                statement.setString(4, rating.voter().toString());
                statement.setInt(5, rating.stars().value());
                statement.setLong(6, rating.when().toEpochMilli());
            });
        });
        loaded.computeIfAbsent(rating.plot(), key -> new ConcurrentHashMap<>()).put(rating.voter(), rating);
    }

    @Override
    public void forget(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        database.inTransaction(sql -> sql.update(DELETE_PLOT, statement -> bindId(statement, plot)));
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
    private Optional<Rating> ratingOf(ResultSet row) throws SQLException {
        Optional<Stars> stars = Stars.parse(row.getInt("stars"));
        if (stars.isEmpty()) {
            logger.warn("event=rating_out_of_range stars={} world={}", row.getInt("stars"), row.getString("world"));
            return Optional.empty();
        }
        return Optional.of(new Rating(
                PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z")),
                UUID.fromString(row.getString("player_id")),
                stars.get(),
                Instant.ofEpochMilli(row.getLong("rated_at"))));
    }
}
