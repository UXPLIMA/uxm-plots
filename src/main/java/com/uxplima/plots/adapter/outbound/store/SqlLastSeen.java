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

public final class SqlLastSeen {

    private final StorageSettings storage;

    private final String selectAllSql;
    private final String selectOneSql;
    private static final List<String> KEY = List.of("player_id");
    private static final List<String> COLUMNS = List.of("player_id", "seen_at", "player_name");

    private final Database database;
    private final Logger logger;
    private final Map<UUID, Instant> loaded = new ConcurrentHashMap<>();

    private final Map<UUID, String> names = new ConcurrentHashMap<>();

    public SqlLastSeen(Database database, StorageSettings storage, Logger logger) {
        this.storage = Objects.requireNonNull(storage, "storage");
        this.selectAllSql = "SELECT player_id, seen_at, player_name FROM " + storage.table("last_seen");
        this.selectOneSql = "SELECT seen_at, player_name FROM " + storage.table("last_seen") + " WHERE player_id = ?";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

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

    public void seen(UUID player, String name, Instant when) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(when, "when");
        names.put(player, name);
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

    public Optional<Instant> of(UUID player) {
        Objects.requireNonNull(player, "player");
        return Optional.ofNullable(loaded.get(player));
    }

    public Optional<String> name(UUID player) {
        Objects.requireNonNull(player, "player");
        return Optional.ofNullable(names.get(player));
    }

    public static Instant later(Instant one, Instant other) {
        return one.isAfter(other) ? one : other;
    }
}
