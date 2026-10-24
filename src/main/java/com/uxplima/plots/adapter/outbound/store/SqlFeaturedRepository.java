package com.uxplima.plots.adapter.outbound.store;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.FeaturedRepository;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.gallery.Featured;
import com.uxplima.plots.domain.gallery.Showcase;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

/**
 * Keeps the gallery's two rows in SQL, with all of them held in memory.
 *
 * <p>Read on every draw of the gallery and written when staff pin something or somebody pays, which is as
 * lopsided as a ratio gets. A server whose staff have pinned nine and whose players have paid for nine is
 * holding eighteen short rows.
 *
 * <p>Nothing here decides whether a row is showing. The times are written down and the clock reads them,
 * so there is one place that answers when a sponsorship ends and it is not a query.
 */
public final class SqlFeaturedRepository implements FeaturedRepository {

    private final String selectSql;
    private final String deleteOneSql;
    private final String insertSql;

    private final Database database;
    private final Logger logger;

    /** Keyed by the pair, because a build may be in both rows and the two are different claims. */
    private final Map<String, Featured> loaded = new ConcurrentHashMap<>();

    public SqlFeaturedRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectSql = "SELECT world, x, z, row_kind, put_by, from_at, until_at FROM " + storage.table("featured");
        this.deleteOneSql =
                "DELETE FROM " + storage.table("featured") + " WHERE world = ? AND x = ? AND z = ? AND row_kind = ?";
        this.insertSql = "INSERT INTO " + storage.table("featured")
                + " (world, x, z, row_kind, put_by, from_at, until_at) VALUES (?, ?, ?, ?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Read them all into memory. Called once, at boot, off the main thread. */
    public void load() {
        Map<String, Featured> found = new ConcurrentHashMap<>();
        database.inTransaction(sql -> sql.query(selectSql, statement -> {}, row -> {
            PlotId plot = new PlotId(row.getString("world"), new PlotCoordinates(row.getInt("x"), row.getInt("z")));
            String kind = row.getString("row_kind");
            Showcase which = Showcase.parse(kind).orElse(null);
            if (which == null) {
                // A row this release does not know is skipped rather than thrown over. An older jar
                // reading a newer estate's table loses one build off a row and keeps the gallery.
                logger.warn("event=featured_unknown_row plot={} row={}", plot, kind);
                return plot.toString();
            }
            found.put(
                    keyOf(plot, which),
                    new Featured(
                            plot,
                            which,
                            UUID.fromString(row.getString("put_by")),
                            Instant.ofEpochMilli(row.getLong("from_at")),
                            Instant.ofEpochMilli(row.getLong("until_at"))));
            return plot.toString();
        }));
        loaded.clear();
        loaded.putAll(found);
    }

    @Override
    public List<Featured> all() {
        return List.copyOf(new ArrayList<>(loaded.values()));
    }

    @Override
    public void put(Featured featured) {
        Objects.requireNonNull(featured, "featured");
        loaded.put(keyOf(featured.plot(), featured.row()), featured);
        database.inTransaction(sql -> {
            sql.update(deleteOneSql, statement -> where(statement, featured.plot(), featured.row()));
            sql.update(insertSql, statement -> {
                where(statement, featured.plot(), featured.row());
                statement.setString(5, featured.by().toString());
                statement.setLong(6, featured.from().toEpochMilli());
                statement.setLong(7, featured.until().toEpochMilli());
            });
        });
    }

    @Override
    public void take(PlotId plot, Showcase row) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(row, "row");
        loaded.remove(keyOf(plot, row));
        database.inTransaction(sql -> sql.update(deleteOneSql, statement -> where(statement, plot, row)));
    }

    /** How many rows are held, which the doctor reports. */
    public int count() {
        return loaded.size();
    }

    private static String keyOf(PlotId plot, Showcase row) {
        return plot + "/" + row.id();
    }

    /** The four columns that name one build in one row, in the order every statement here writes them. */
    private static void where(java.sql.PreparedStatement statement, PlotId plot, Showcase row)
            throws java.sql.SQLException {
        statement.setString(1, plot.world());
        statement.setInt(2, plot.coordinates().x());
        statement.setInt(3, plot.coordinates().z());
        statement.setString(4, row.id());
    }
}
