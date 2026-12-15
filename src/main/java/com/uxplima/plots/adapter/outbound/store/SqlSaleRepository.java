package com.uxplima.plots.adapter.outbound.store;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.SaleRepository;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForSale;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

public final class SqlSaleRepository implements SaleRepository {

    private final String selectSql;
    private final String deleteSql;
    private final String insertSql;

    private final Database database;
    private final Logger logger;

    private final Map<PlotId, ForSale> loaded = new ConcurrentHashMap<>();

    public SqlSaleRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectSql = "SELECT world, x, z, seller_id, currency, amount, listed_at FROM " + storage.table("sale");
        this.deleteSql = "DELETE FROM " + storage.table("sale") + " WHERE world = ? AND x = ? AND z = ?";
        this.insertSql = "INSERT INTO " + storage.table("sale")
                + " (world, x, z, seller_id, currency, amount, listed_at) VALUES (?, ?, ?, ?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void load() {
        Map<PlotId, ForSale> found = new ConcurrentHashMap<>();
        database.inTransaction(sql -> sql.query(selectSql, statement -> {}, row -> {
            PlotId plot = PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z"));
            CurrencyId currency = CurrencyId.parse(row.getString("currency")).orElse(null);
            BigDecimal amount = amountOf(row.getString("amount"));
            if (currency == null || amount == null) {
                logger.warn("event=sale_unreadable plot={} currency={}", plot, row.getString("currency"));
                return plot;
            }
            found.put(
                    plot,
                    new ForSale(
                            plot,
                            UUID.fromString(row.getString("seller_id")),
                            new Money(currency, amount),
                            Instant.ofEpochMilli(row.getLong("listed_at"))));
            return plot;
        }));

        loaded.clear();
        loaded.putAll(found);
    }

    public int size() {
        return loaded.size();
    }

    @Override
    public List<ForSale> all() {
        List<ForSale> found = new ArrayList<>(loaded.values());
        found.sort(Comparator.comparing(ForSale::listedAt)
                .reversed()
                .thenComparing(sale -> sale.plot().toString()));
        return List.copyOf(found);
    }

    @Override
    public Optional<ForSale> of(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return Optional.ofNullable(loaded.get(plot));
    }

    @Override
    public void save(ForSale sale) {
        Objects.requireNonNull(sale, "sale");
        database.inTransaction(sql -> {
            sql.update(deleteSql, statement -> bind(statement, sale.plot()));
            sql.update(insertSql, statement -> {
                bind(statement, sale.plot());
                statement.setString(4, sale.seller().toString());
                statement.setString(5, sale.price().currency().id());
                statement.setString(6, sale.price().amount().toPlainString());
                statement.setLong(7, sale.listedAt().toEpochMilli());
            });
        });
        loaded.put(sale.plot(), sale);
    }

    @Override
    public void remove(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        database.inTransaction(sql -> sql.update(deleteSql, statement -> bind(statement, plot)));
        loaded.remove(plot);
    }

    private static void bind(PreparedStatement statement, PlotId plot) throws SQLException {
        statement.setString(1, plot.world());
        statement.setInt(2, plot.x());
        statement.setInt(3, plot.z());
    }

    private @org.jspecify.annotations.Nullable BigDecimal amountOf(String written) {
        try {
            return new BigDecimal(written);
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }
}
