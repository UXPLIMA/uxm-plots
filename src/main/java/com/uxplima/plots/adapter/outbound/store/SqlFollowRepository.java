package com.uxplima.plots.adapter.outbound.store;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import com.uxplima.plots.application.port.FollowRepository;
import com.uxplima.plots.domain.social.Follow;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

/**
 * Keeps follows in SQL, with all of them held in memory.
 *
 * <p>Read on every milestone and on every pass of the level watch, written when somebody presses a button.
 * A follow is four columns and a server with a busy social graph has a few thousand, so holding them all
 * costs nothing worth naming.
 *
 * <p>Copy on write, like the guestbook and the reports, and for the same reason: read far more often than
 * written, a reader never locks, and the copy is paid by the one person pressing.
 */
public final class SqlFollowRepository implements FollowRepository {

    private final String selectAllSql;
    private final String deleteOneSql;
    private final String insertSql;

    private final Database database;
    private final Logger logger;

    private final List<Follow> loaded = new CopyOnWriteArrayList<>();

    public SqlFollowRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectAllSql = "SELECT follower_id, builder_id, since, muted FROM " + storage.table("follow");
        this.deleteOneSql = "DELETE FROM " + storage.table("follow") + " WHERE follower_id = ? AND builder_id = ?";
        this.insertSql = "INSERT INTO " + storage.table("follow")
                + " (follower_id, builder_id, since, muted) VALUES (?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Read every follow into memory. Called once, at boot, off the main thread. */
    public void load() {
        List<Follow> found = new ArrayList<>();
        database.inTransaction(sql -> sql.query(selectAllSql, statement -> {}, row -> {
            try {
                found.add(new Follow(
                        UUID.fromString(row.getString("follower_id")),
                        UUID.fromString(row.getString("builder_id")),
                        Instant.ofEpochMilli(row.getLong("since")),
                        row.getInt("muted") != 0));
            } catch (IllegalArgumentException unreadable) {
                // A row where somebody follows themselves, or an id that is not one. Dropped rather than
                // thrown over: one bad row must not stop a server from starting.
                logger.warn("event=follow_unreadable reason={}", unreadable.getMessage());
            }
            return row.getString("follower_id");
        }));
        loaded.clear();
        loaded.addAll(found);
    }

    /** How many follows are held, which the doctor reports. */
    public int size() {
        return loaded.size();
    }

    @Override
    public List<Follow> followersOf(UUID builder) {
        Objects.requireNonNull(builder, "builder");
        return loaded.stream()
                .filter(follow -> follow.builder().equals(builder))
                .toList();
    }

    @Override
    public List<Follow> followedBy(UUID follower) {
        Objects.requireNonNull(follower, "follower");
        List<Follow> found = new ArrayList<>(loaded.stream()
                .filter(follow -> follow.follower().equals(follower))
                .toList());
        found.sort(Comparator.comparing(Follow::since).reversed());
        return List.copyOf(found);
    }

    @Override
    public Optional<Follow> find(UUID follower, UUID builder) {
        Objects.requireNonNull(follower, "follower");
        Objects.requireNonNull(builder, "builder");
        return loaded.stream()
                .filter(follow ->
                        follow.follower().equals(follower) && follow.builder().equals(builder))
                .findFirst();
    }

    @Override
    public Set<UUID> everybodyFollowed() {
        Set<UUID> found = new LinkedHashSet<>();
        for (Follow follow : loaded) {
            found.add(follow.builder());
        }
        return Set.copyOf(found);
    }

    @Override
    public void save(Follow follow) {
        Objects.requireNonNull(follow, "follow");
        database.inTransaction(sql -> {
            sql.update(deleteOneSql, statement -> bind(statement, follow.follower(), follow.builder()));
            sql.update(insertSql, statement -> {
                bind(statement, follow.follower(), follow.builder());
                statement.setLong(3, follow.since().toEpochMilli());
                statement.setInt(4, follow.muted() ? 1 : 0);
            });
        });
        loaded.removeIf(other ->
                other.follower().equals(follow.follower()) && other.builder().equals(follow.builder()));
        loaded.add(follow);
    }

    @Override
    public void remove(UUID follower, UUID builder) {
        Objects.requireNonNull(follower, "follower");
        Objects.requireNonNull(builder, "builder");
        database.inTransaction(sql -> sql.update(deleteOneSql, statement -> bind(statement, follower, builder)));
        loaded.removeIf(
                follow -> follow.follower().equals(follower) && follow.builder().equals(builder));
    }

    private static void bind(PreparedStatement statement, UUID follower, UUID builder) throws SQLException {
        statement.setString(1, follower.toString());
        statement.setString(2, builder.toString());
    }
}
