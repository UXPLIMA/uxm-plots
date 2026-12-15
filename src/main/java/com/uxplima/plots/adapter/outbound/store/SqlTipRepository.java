package com.uxplima.plots.adapter.outbound.store;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.TipRepository;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

public final class SqlTipRepository implements TipRepository {

    private final String selectAllSql;
    private final String deleteOneSql;
    private final String deletePlotSql;
    private final String insertSql;

    private final Database database;
    private final Logger logger;

    private final Map<PlotId, Map<CurrencyId, Money>> loaded = new ConcurrentHashMap<>();

    public SqlTipRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectAllSql = "SELECT world, x, z, currency, total FROM " + storage.table("tip");
        this.deleteOneSql =
                "DELETE FROM " + storage.table("tip") + " WHERE world = ? AND x = ? AND z = ? AND currency = ?";
        this.deletePlotSql = "DELETE FROM " + storage.table("tip") + " WHERE world = ? AND x = ? AND z = ?";
        this.insertSql =
                "INSERT INTO " + storage.table("tip") + " (world, x, z, currency, total) VALUES (?, ?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void load() {
        Map<PlotId, Map<CurrencyId, Money>> found = new LinkedHashMap<>();
        database.inTransaction(sql -> sql.query(selectAllSql, statement -> {}, row -> {
            PlotId plot = PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z"));
            totalOf(row)
                    .ifPresent(money -> found.computeIfAbsent(plot, key -> new LinkedHashMap<>())
                            .put(money.currency(), money));
            return row.getString("world");
        }));
        loaded.clear();
        found.forEach((plot, totals) -> loaded.put(plot, new ConcurrentHashMap<>(totals)));
    }

    public int size() {
        int count = 0;
        for (Map<CurrencyId, Money> totals : loaded.values()) {
            count += totals.size();
        }
        return count;
    }

    @Override
    public List<Money> of(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        List<Money> held = new ArrayList<>(loaded.getOrDefault(plot, Map.of()).values());
        held.sort(Comparator.naturalOrder());
        return List.copyOf(held);
    }

    @Override
    public void add(PlotId plot, Money amount) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(amount, "amount");
        Money before = loaded.getOrDefault(plot, Map.of()).get(amount.currency());
        Money after = before == null ? amount : before.plus(amount);
        database.inTransaction(sql -> {
            sql.update(deleteOneSql, statement -> {
                bindId(statement, plot);
                statement.setString(4, amount.currency().id());
            });
            sql.update(insertSql, statement -> {
                bindId(statement, plot);
                statement.setString(4, amount.currency().id());
                statement.setString(5, after.amount().toPlainString());
            });
        });
        loaded.computeIfAbsent(plot, key -> new ConcurrentHashMap<>()).put(amount.currency(), after);
    }

    @Override
    public void forget(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        database.inTransaction(sql -> sql.update(deletePlotSql, statement -> bindId(statement, plot)));
        loaded.remove(plot);
    }

    private static void bindId(PreparedStatement statement, PlotId plot) throws SQLException {
        statement.setString(1, plot.world());
        statement.setInt(2, plot.x());
        statement.setInt(3, plot.z());
    }

    private Optional<Money> totalOf(ResultSet row) throws SQLException {
        Optional<CurrencyId> currency = CurrencyId.parse(row.getString("currency"));
        if (currency.isEmpty()) {
            logger.warn("event=tip_unreadable reason=currency value={}", row.getString("currency"));
            return Optional.empty();
        }
        try {
            return Optional.of(new Money(currency.get(), new BigDecimal(row.getString("total"))));
        } catch (IllegalArgumentException notANumber) {
            logger.warn("event=tip_unreadable reason=total value={}", row.getString("total"));
            return Optional.empty();
        }
    }
}
