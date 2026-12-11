package com.uxplima.plots.adapter.outbound.store;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

/**
 * When each player was last on any server of the network, held in memory and read again from the table.
 *
 * <p>Asked by the expiry, which is asked from windows and sweeps alike, so it answers from memory and never from a
 * query. Written on a join and a quit, on the async lane. Read again every minute, so a server hears the others: an
 * owner's absence is counted in days, and a minute behind is nobody's problem.
 */
public final class SqlLastSeen {

    private final StorageSettings storage;

    private final String selectAllSql;
    private final String selectOneSql;
    private static final List<String> KEY = List.of("player_id");
    private static final List<String> COLUMNS = List.of("player_id", "seen_at", "player_name");

    private final Database database;
    private final Logger logger;
    private final Map<UUID, Instant> loaded = new ConcurrentHashMap<>();

    /** The name each player last joined under, for a server that never met them. */
    private final Map<UUID, String> names = new ConcurrentHashMap<>();

    public SqlLastSeen(Database database, StorageSettings storage, Logger logger) {
        this.storage = Objects.requireNonNull(storage, "storage");
        this.selectAllSql = "SELECT player_id, seen_at, player_name FROM " + storage.table("last_seen");
        this.selectOneSql = "SELECT seen_at, player_name FROM " + storage.table("last_seen") + " WHERE player_id = ?";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Read the table again, keeping the later of what is held and what is read. Off the main thread. */
    public void load() {
        Map<UUID, Instant> read = new HashMap<>();
        Map<UUID, String> named = new HashMap<>();
        database.inTransaction(sql -> sql.query(selectAllSql, statement -> {}, row -> {
            UUID player = UUID.fromString(row.getString("player_id"));
            read.put(player, Instant.ofEpochMilli(row.getLong("seen_at")));
            String name = row.getString("player_name");
            if (name != null && !name.isBlank()) {
                named.put(player, name);
            }
            return row.getString("player_id");
        }));
        names.putAll(named);
        read.forEach((player, when) -> loaded.merge(player, when, SqlLastSeen::later));
    }

    /**
     * Read one player's row now, for the moment they log in.
     *
     * <p>A player who left one server and joined another a few seconds later was read on the second as away since
     * the start of time, because its copy was up to a minute old. Called at pre-login, which is off the main thread.
     */
    public void refresh(UUID player) {
        Objects.requireNonNull(player, "player");
        try {
            database.inTransaction(sql ->
                    sql.query(selectOneSql, statement -> statement.setString(1, player.toString()), row -> {
                        String name = row.getString("player_name");
                        if (name != null && !name.isBlank()) {
                            names.put(player, name);
                        }
                        return loaded.merge(player, Instant.ofEpochMilli(row.getLong("seen_at")), SqlLastSeen::later);
                    }));
        } catch (RuntimeException unreadable) {
            logger.warn("event=last_seen_not_read player={}", player, unreadable);
        }
    }

    /** They are here now. Written through, on the caller's lane, which is the async one. */
    public void seen(UUID player, String name, Instant when) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(when, "when");
        names.put(player, name);
        // The later of what is held and what is new, so a moment that arrives late never writes over a newer one.
        Instant kept = loaded.merge(player, when, SqlLastSeen::later);
        try {
            String upsert = database.dialect().upsert(storage.table("last_seen"), KEY, COLUMNS);
            database.inTransaction(sql -> sql.update(upsert, statement -> {
                statement.setString(1, player.toString());
                statement.setLong(2, Objects.requireNonNull(kept, "kept").toEpochMilli());
                statement.setString(3, name);
            }));
        } catch (RuntimeException unwritable) {
            logger.warn("event=last_seen_not_written player={}", player, unwritable);
        }
    }

    /** When they were last on any server, or nothing when no server has written them down. */
    public Optional<Instant> of(UUID player) {
        Objects.requireNonNull(player, "player");
        return Optional.ofNullable(loaded.get(player));
    }

    /** The name they last joined under on any server, or nothing when no server has written one down. */
    public Optional<String> name(UUID player) {
        Objects.requireNonNull(player, "player");
        return Optional.ofNullable(names.get(player));
    }

    /** The later of two moments. */
    public static Instant later(Instant one, Instant other) {
        return one.isAfter(other) ? one : other;
    }
}
