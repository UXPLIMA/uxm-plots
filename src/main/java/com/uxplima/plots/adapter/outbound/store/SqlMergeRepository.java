package com.uxplima.plots.adapter.outbound.store;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.MergeRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.merge.Merged;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

/**
 * Keeps the merges in SQL, with all of them held in memory.
 *
 * <p>Asked on every question about every plot, which on a busy server is hundreds of times a second. It is
 * a map read and it has to stay one. Written when somebody merges, which is rare.
 *
 * <p>The map is by member rather than by root, because the question is always "what holds this plot" and
 * never "what does this root hold". The root has an entry pointing at its own group, so there is no special
 * case anywhere for asking about a root.
 */
public final class SqlMergeRepository implements MergeRepository {

    private final String selectSql;
    private final String deleteOneSql;
    private final String deleteGroupSql;
    private final String insertSql;

    private final Database database;
    private final Logger logger;

    /** Every plot that is part of a group, pointing at the group. One read answers everything. */
    private final Map<PlotId, Merged> byMember = new ConcurrentHashMap<>();

    public SqlMergeRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectSql = "SELECT world, x, z, root_world, root_x, root_z FROM " + storage.table("merge");
        this.deleteOneSql = "DELETE FROM " + storage.table("merge") + " WHERE world = ? AND x = ? AND z = ?";
        this.deleteGroupSql =
                "DELETE FROM " + storage.table("merge") + " WHERE root_world = ? AND root_x = ? AND root_z = ?";
        this.insertSql = "INSERT INTO " + storage.table("merge")
                + " (world, x, z, root_world, root_x, root_z) VALUES (?, ?, ?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Read every merge into memory. Called once, at boot, off the main thread. */
    public void load() {
        Map<PlotId, Set<PlotId>> groups = new LinkedHashMap<>();
        database.inTransaction(sql -> sql.query(selectSql, statement -> {}, row -> {
            PlotId member = PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z"));
            PlotId root = PlotId.of(row.getString("root_world"), row.getInt("root_x"), row.getInt("root_z"));
            groups.computeIfAbsent(root, key -> new LinkedHashSet<>()).add(member);
            return member;
        }));

        byMember.clear();
        groups.forEach((root, members) -> {
            if (!members.contains(root) || members.size() < 2) {
                // A group whose root is not in it, or that holds one plot, is half a write that did not
                // finish. Dropped rather than thrown over: it costs one merge and must not cost a boot,
                // and the plots go back to being separate plots, which is what they look like anyway.
                logger.warn("event=merge_incomplete root={} members={}", root, members.size());
                return;
            }
            Merged group = new Merged(root, members);
            members.forEach(member -> byMember.put(member, group));
        });
    }

    /** How many plots are part of a merge, which the doctor reports. */
    public int size() {
        return byMember.size();
    }

    @Override
    public Optional<Merged> groupHolding(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return Optional.ofNullable(byMember.get(plot));
    }

    @Override
    public void save(Merged merged) {
        Objects.requireNonNull(merged, "merged");
        database.inTransaction(sql -> {
            // Written whole rather than row by row. A group is a handful of rows, and rewriting them is one
            // shape that cannot disagree with the value it came from.
            sql.update(deleteGroupSql, statement -> bind(statement, merged.root()));
            for (PlotId member : merged.members()) {
                sql.update(deleteOneSql, statement -> bind(statement, member));
                sql.update(insertSql, statement -> {
                    bind(statement, member);
                    statement.setString(4, merged.root().world());
                    statement.setInt(5, merged.root().x());
                    statement.setInt(6, merged.root().z());
                });
            }
        });
        merged.members().forEach(member -> byMember.put(member, merged));
    }

    @Override
    public void remove(PlotId root) {
        Objects.requireNonNull(root, "root");
        Optional<Merged> group = groupHolding(root);
        database.inTransaction(sql -> sql.update(deleteGroupSql, statement -> bind(statement, root)));
        group.ifPresent(held -> held.members().forEach(byMember::remove));
    }

    private static void bind(PreparedStatement statement, PlotId plot) throws SQLException {
        statement.setString(1, plot.world());
        statement.setInt(2, plot.x());
        statement.setInt(3, plot.z());
    }
}
