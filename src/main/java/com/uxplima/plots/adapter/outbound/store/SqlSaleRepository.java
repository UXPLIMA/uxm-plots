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

/**
 * Keeps the market in SQL, with all of it held in memory.
 *
 * <p>Asked whenever somebody walks onto a plot that might be for sale and whenever the market is browsed,
 * and written when somebody puts a sign up or takes one down. Small in every direction: a busy server has a
 * few hundred plots on the market at once.
 *
 * <p>The amount is kept as text rather than as a number, the way every other amount in this plugin is. A
 * double loses the last penny of a big price and a server's currency is somebody's real money.
 */
public final class SqlSaleRepository implements SaleRepository {

    private final String selectSql;
    private final String deleteSql;
    private final String insertSql;

    private final Database database;
    private final Logger logger;

    /** Every sign up right now, by plot. */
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

    /** Read the market into memory. Called once, at boot, off the main thread. */
    public void load() {
        Map<PlotId, ForSale> found = new ConcurrentHashMap<>();
        database.inTransaction(sql -> sql.query(selectSql, statement -> {}, row -> {
            PlotId plot = PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z"));
            CurrencyId currency = CurrencyId.parse(row.getString("currency")).orElse(null);
            BigDecimal amount = amountOf(row.getString("amount"));
            if (currency == null || amount == null) {
                // A sign naming money this release cannot read is dropped rather than thrown over. It costs
                // one listing and it must not cost a boot, and the plot is simply not on the market.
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

    /** How many plots are on the market, which the doctor reports. */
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
            // Written as a delete and an insert rather than worked out. A sign is one row and changing a
            // price is putting a new sign up, which is one shape that cannot disagree with itself.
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
