package com.uxplima.plots.adapter.outbound.store;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.UnlockRepository;
import com.uxplima.plots.domain.shop.Unlock;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

/**
 * Keeps what players own in SQL, with all of it held in memory.
 *
 * <p>Asked on every use of every decoration, which on a busy server is several times a second, and written
 * once per purchase. That ratio is the same one the plot store has and it gets the same answer: hold the
 * lot. A server where every player owns twenty things and ten thousand have ever logged in holds two
 * hundred thousand short rows, which is a few megabytes.
 *
 * <p>There is no delete and no update. A row written here is written once and read for ever.
 */
public final class SqlUnlockRepository implements UnlockRepository {

    private final String selectSql;
    private final String insertSql;

    private final Database database;
    private final Logger logger;

    /** What each player owns. Copy on write per player, because a read happens far more often. */
    private final Map<UUID, List<Unlock>> loaded = new ConcurrentHashMap<>();

    public SqlUnlockRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectSql = "SELECT player_id, kind, entry, bought_at FROM " + storage.table("unlock");
        this.insertSql =
                "INSERT INTO " + storage.table("unlock") + " (player_id, kind, entry, bought_at) VALUES (?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Read everything into memory. Called once, at boot, off the main thread. */
    public void load() {
        Map<UUID, List<Unlock>> found = new ConcurrentHashMap<>();
        database.inTransaction(sql -> sql.query(selectSql, statement -> {}, row -> {
            UUID player = UUID.fromString(row.getString("player_id"));
            found.computeIfAbsent(player, key -> new ArrayList<>())
                    .add(new Unlock(
                            player,
                            row.getString("kind"),
                            row.getString("entry"),
                            Instant.ofEpochMilli(row.getLong("bought_at"))));
            return player;
        }));

        loaded.clear();
        found.forEach((player, owned) -> {
            owned.sort(Comparator.comparing(Unlock::boughtAt));
            loaded.put(player, List.copyOf(owned));
        });
    }

    /** How many unlocks are held, which the doctor reports. */
    public int size() {
        int count = 0;
        for (List<Unlock> owned : loaded.values()) {
            count += owned.size();
        }
        return count;
    }

    @Override
    public List<Unlock> of(UUID player) {
        Objects.requireNonNull(player, "player");
        return loaded.getOrDefault(player, List.of());
    }

    @Override
    public boolean has(UUID player, String kind, String entry) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(entry, "entry");
        for (Unlock owned : of(player)) {
            if (owned.is(kind, entry)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void save(Unlock unlock) {
        Objects.requireNonNull(unlock, "unlock");
        if (has(unlock.player(), unlock.kind(), unlock.entry())) {
            // Already theirs. Nothing is written and nothing is charged: a second buy of the same thing is
            // somebody pressing a button twice, and the shop's whole promise is that it is bought once.
            return;
        }
        database.inTransaction(sql -> sql.update(insertSql, statement -> {
            statement.setString(1, unlock.player().toString());
            statement.setString(2, unlock.kind());
            statement.setString(3, unlock.entry());
            statement.setLong(4, unlock.boughtAt().toEpochMilli());
        }));
        List<Unlock> owned = new ArrayList<>(of(unlock.player()));
        owned.add(unlock);
        loaded.put(unlock.player(), List.copyOf(owned));
        logger.debug("event=unlock_bought player={} kind={} entry={}", unlock.player(), unlock.kind(), unlock.entry());
    }
}
