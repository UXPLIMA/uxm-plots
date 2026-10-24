package com.uxplima.plots.adapter.outbound.store;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.AcrossServers;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.across.Handoff;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;

/**
 * Where the estate's worlds are, and who is walking between them, in the shared database.
 *
 * <p>The database rather than the message transport, and that is the point: this is state rather than
 * news. A server that joins the estate needs to know where every world is, and a message it missed while
 * it was down would leave it guessing. Rows are written again on a timer and read when somebody asks.
 *
 * <p><b>A world's row goes stale rather than being deleted.</b> A server that crashes never gets to say
 * it is leaving, so nothing may depend on it saying so: the row simply stops being refreshed, and a row
 * nobody has refreshed lately is a server that is not there. That is the only shape that survives a
 * server being killed.
 */
public final class SqlAcrossServers implements AcrossServers {

    private final String selectWorldsSql;
    private final String deleteWorldSql;
    private final String insertWorldSql;

    private final String selectTravelSql;
    private final String deleteTravelSql;
    private final String insertTravelSql;

    private final Database database;
    private final Clock clock;
    private final Duration stale;

    /** Where each world is, and when its server last said so. Read on every cross-server visit. */
    private final Map<String, Seen> where = new ConcurrentHashMap<>();

    private record Seen(String server, Instant at) {}

    public SqlAcrossServers(Database database, StorageSettings storage, Clock clock, Duration stale) {
        Objects.requireNonNull(storage, "storage");
        this.selectWorldsSql = "SELECT world, server, seen_at FROM " + storage.table("server_world");
        this.deleteWorldSql = "DELETE FROM " + storage.table("server_world") + " WHERE world = ?";
        this.insertWorldSql =
                "INSERT INTO " + storage.table("server_world") + " (world, server, seen_at) VALUES (?, ?, ?)";
        this.selectTravelSql = "SELECT world, x, z, made_at FROM " + storage.table("travel") + " WHERE player_id = ?";
        this.deleteTravelSql = "DELETE FROM " + storage.table("travel") + " WHERE player_id = ?";
        this.insertTravelSql =
                "INSERT INTO " + storage.table("travel") + " (player_id, world, x, z, made_at) VALUES (?, ?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.stale = Objects.requireNonNull(stale, "stale");
    }

    /** Read where everything is. Called at boot and again whenever this server says where it is. */
    public void load() {
        Map<String, Seen> found = new ConcurrentHashMap<>();
        database.inTransaction(sql -> sql.query(selectWorldsSql, statement -> {}, row -> {
            String world = row.getString("world");
            found.put(world, new Seen(row.getString("server"), Instant.ofEpochMilli(row.getLong("seen_at"))));
            return world;
        }));
        where.clear();
        where.putAll(found);
    }

    @Override
    public void hereIAm(String server, Collection<String> worlds) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(worlds, "worlds");
        long now = clock.instant().toEpochMilli();
        database.inTransaction(sql -> {
            for (String world : worlds) {
                // Written as a delete and an insert rather than worked out. A world moving from one
                // server to another is an operator editing two files, and the last server to say so is
                // the one that has it.
                sql.update(deleteWorldSql, statement -> statement.setString(1, world));
                sql.update(insertWorldSql, statement -> {
                    statement.setString(1, world);
                    statement.setString(2, server);
                    statement.setLong(3, now);
                });
            }
        });
        load();
    }

    @Override
    public Optional<String> whoHas(String world) {
        Objects.requireNonNull(world, "world");
        Seen seen = where.get(world);
        if (seen == null) {
            return Optional.empty();
        }
        // A row nobody has refreshed lately is a server that is not there. A server that crashes never
        // gets to say it is leaving, so nothing here may depend on it saying so.
        return seen.at().plus(stale).isBefore(clock.instant()) ? Optional.empty() : Optional.of(seen.server());
    }

    @Override
    public void onTheirWay(Handoff handoff) {
        Objects.requireNonNull(handoff, "handoff");
        database.inTransaction(sql -> {
            sql.update(
                    deleteTravelSql,
                    statement -> statement.setString(1, handoff.player().toString()));
            sql.update(insertTravelSql, statement -> {
                statement.setString(1, handoff.player().toString());
                bind(statement, handoff.plot());
                statement.setLong(5, handoff.madeAt().toEpochMilli());
            });
        });
    }

    @Override
    public Optional<Handoff> arriving(UUID player) {
        Objects.requireNonNull(player, "player");
        Handoff[] found = {null};
        database.inTransaction(sql -> {
            sql.query(selectTravelSql, statement -> statement.setString(1, player.toString()), row -> {
                found[0] = new Handoff(
                        player,
                        PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z")),
                        Instant.ofEpochMilli(row.getLong("made_at")));
                return player;
            });
            // Taken rather than read, and deleted whether or not the caller uses it. A note left behind
            // by a server that decided against it is a note that acts a week later.
            sql.update(deleteTravelSql, statement -> statement.setString(1, player.toString()));
        });
        return Optional.ofNullable(found[0]);
    }

    @Override
    public int worldsKnown() {
        int count = 0;
        for (String world : where.keySet()) {
            if (whoHas(world).isPresent()) {
                count++;
            }
        }
        return count;
    }

    private static void bind(PreparedStatement statement, PlotId plot) throws SQLException {
        statement.setString(2, plot.world());
        statement.setInt(3, plot.x());
        statement.setInt(4, plot.z());
    }
}
