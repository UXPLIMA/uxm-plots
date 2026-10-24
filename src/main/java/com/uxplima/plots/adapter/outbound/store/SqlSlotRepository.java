package com.uxplima.plots.adapter.outbound.store;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.SlotRepository;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

/**
 * Keeps the bought slots in SQL, with all of them held in memory.
 *
 * <p>Asked every time anybody claims a plot and written once per purchase, which is about as lopsided as
 * a ratio gets. A server where a thousand players have ever bought one holds a thousand short rows.
 *
 * <p>Nothing here deletes and nothing here writes a smaller number than it read. A count that could go
 * down is a count somebody's purchase can go missing from.
 */
public final class SqlSlotRepository implements SlotRepository {

    private final String selectSql;
    private final String deleteOneSql;
    private final String insertSql;

    private final Database database;
    private final Logger logger;

    private final Map<UUID, Integer> loaded = new ConcurrentHashMap<>();

    public SqlSlotRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectSql = "SELECT player_id, slots FROM " + storage.table("slot");
        this.deleteOneSql = "DELETE FROM " + storage.table("slot") + " WHERE player_id = ?";
        this.insertSql = "INSERT INTO " + storage.table("slot") + " (player_id, slots) VALUES (?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Read them all into memory. Called once, at boot, off the main thread. */
    public void load() {
        Map<UUID, Integer> found = new ConcurrentHashMap<>();
        database.inTransaction(sql -> sql.query(selectSql, statement -> {}, row -> {
            UUID player = UUID.fromString(row.getString("player_id"));
            found.put(player, row.getInt("slots"));
            return player;
        }));
        loaded.clear();
        loaded.putAll(found);
    }

    @Override
    public int of(UUID player) {
        Objects.requireNonNull(player, "player");
        return loaded.getOrDefault(player, 0);
    }

    @Override
    public int add(UUID player, int slots) {
        Objects.requireNonNull(player, "player");
        if (slots < 1) {
            // Nothing to add. Refused rather than written, because a call asking to add nought or less is
            // a caller that has worked something out wrongly and the row must not move for it.
            return of(player);
        }
        int held = of(player) + slots;
        database.inTransaction(sql -> {
            // The row is rewritten rather than incremented in SQL, because the count in memory is the one
            // every claim reads and the two have to be written from the same number.
            sql.update(deleteOneSql, statement -> statement.setString(1, player.toString()));
            sql.update(insertSql, statement -> {
                statement.setString(1, player.toString());
                statement.setInt(2, held);
            });
        });
        loaded.put(player, held);
        logger.debug("event=slot_bought player={} slots={}", player, held);
        return held;
    }

    @Override
    public int buyers() {
        return loaded.size();
    }
}
