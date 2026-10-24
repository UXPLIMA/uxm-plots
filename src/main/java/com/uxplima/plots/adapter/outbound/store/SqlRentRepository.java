package com.uxplima.plots.adapter.outbound.store;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.RentRepository;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForRent;
import com.uxplima.plots.domain.sale.Tenancy;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

/**
 * Keeps the lettings in SQL, with all of them held in memory.
 *
 * <p>The tenancy is asked on every block event on a plot somebody might be renting, so it is a map read and
 * never a query. The signs are read when somebody browses, which is rare, and held with them because they
 * are the same handful of rows.
 *
 * <p>Nothing here deletes a tenancy. A tenancy that has run out is a row worth keeping: it is how a tenant
 * who comes back next month is offered a renewal rather than a fresh start.
 */
public final class SqlRentRepository implements RentRepository {

    private final String selectOffersSql;
    private final String deleteOfferSql;
    private final String insertOfferSql;

    private final String selectTenanciesSql;
    private final String deleteTenancySql;
    private final String insertTenancySql;

    private final Database database;
    private final Logger logger;

    private final Map<PlotId, ForRent> offers = new ConcurrentHashMap<>();
    private final Map<PlotId, Tenancy> tenancies = new ConcurrentHashMap<>();

    public SqlRentRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectOffersSql = "SELECT world, x, z, owner_id, currency, amount, period_seconds, listed_at FROM "
                + storage.table("rent");
        this.deleteOfferSql = "DELETE FROM " + storage.table("rent") + " WHERE world = ? AND x = ? AND z = ?";
        this.insertOfferSql = "INSERT INTO " + storage.table("rent")
                + " (world, x, z, owner_id, currency, amount, period_seconds, listed_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        this.selectTenanciesSql =
                "SELECT world, x, z, tenant_id, owner_id, from_at, until_at FROM " + storage.table("tenancy");
        this.deleteTenancySql = "DELETE FROM " + storage.table("tenancy") + " WHERE world = ? AND x = ? AND z = ?";
        this.insertTenancySql = "INSERT INTO " + storage.table("tenancy")
                + " (world, x, z, tenant_id, owner_id, from_at, until_at) VALUES (?, ?, ?, ?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Read both into memory. Called once, at boot, off the main thread. */
    public void load() {
        Map<PlotId, ForRent> readOffers = new ConcurrentHashMap<>();
        Map<PlotId, Tenancy> readTenancies = new ConcurrentHashMap<>();

        database.inTransaction(sql -> {
            sql.query(selectOffersSql, statement -> {}, row -> {
                PlotId plot = PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z"));
                CurrencyId currency =
                        CurrencyId.parse(row.getString("currency")).orElse(null);
                BigDecimal amount = amountOf(row.getString("amount"));
                if (currency == null || amount == null) {
                    // A sign naming money this release cannot read costs one listing and must not cost a
                    // boot. The plot is simply not on offer.
                    logger.warn("event=rent_offer_unreadable plot={}", plot);
                    return plot;
                }
                readOffers.put(
                        plot,
                        new ForRent(
                                plot,
                                UUID.fromString(row.getString("owner_id")),
                                new Money(currency, amount),
                                Duration.ofSeconds(row.getLong("period_seconds")),
                                Instant.ofEpochMilli(row.getLong("listed_at"))));
                return plot;
            });
            sql.query(selectTenanciesSql, statement -> {}, row -> {
                PlotId plot = PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z"));
                readTenancies.put(
                        plot,
                        new Tenancy(
                                plot,
                                UUID.fromString(row.getString("tenant_id")),
                                UUID.fromString(row.getString("owner_id")),
                                Instant.ofEpochMilli(row.getLong("from_at")),
                                Instant.ofEpochMilli(row.getLong("until_at"))));
                return plot;
            });
        });

        offers.clear();
        offers.putAll(readOffers);
        tenancies.clear();
        tenancies.putAll(readTenancies);
    }

    /** How many signs are up, which the doctor reports. */
    public int offerCount() {
        return offers.size();
    }

    /** How many tenancies are held, run out or not, which the doctor reports. */
    public int tenancyCount() {
        return tenancies.size();
    }

    @Override
    public List<ForRent> allOffers() {
        List<ForRent> found = new ArrayList<>(offers.values());
        found.sort(Comparator.comparing(ForRent::listedAt)
                .reversed()
                .thenComparing(offer -> offer.plot().toString()));
        return List.copyOf(found);
    }

    @Override
    public Optional<ForRent> offerOn(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return Optional.ofNullable(offers.get(plot));
    }

    @Override
    public void saveOffer(ForRent offer) {
        Objects.requireNonNull(offer, "offer");
        database.inTransaction(sql -> {
            sql.update(deleteOfferSql, statement -> bind(statement, offer.plot()));
            sql.update(insertOfferSql, statement -> {
                bind(statement, offer.plot());
                statement.setString(4, offer.owner().toString());
                statement.setString(5, offer.price().currency().id());
                statement.setString(6, offer.price().amount().toPlainString());
                statement.setLong(7, offer.period().toSeconds());
                statement.setLong(8, offer.listedAt().toEpochMilli());
            });
        });
        offers.put(offer.plot(), offer);
    }

    @Override
    public void removeOffer(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        database.inTransaction(sql -> sql.update(deleteOfferSql, statement -> bind(statement, plot)));
        offers.remove(plot);
    }

    @Override
    public Optional<Tenancy> tenancyOn(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return Optional.ofNullable(tenancies.get(plot));
    }

    @Override
    public List<Tenancy> tenanciesOf(UUID tenant) {
        Objects.requireNonNull(tenant, "tenant");
        List<Tenancy> found = new ArrayList<>();
        for (Tenancy tenancy : tenancies.values()) {
            if (tenancy.tenant().equals(tenant)) {
                found.add(tenancy);
            }
        }
        found.sort(Comparator.comparing(Tenancy::until).reversed());
        return List.copyOf(found);
    }

    @Override
    public void saveTenancy(Tenancy tenancy) {
        Objects.requireNonNull(tenancy, "tenancy");
        database.inTransaction(sql -> {
            // A plot has one tenancy at a time, so writing one is replacing the row rather than working
            // out what moved. The delete here is the row being rewritten and never a tenancy being ended.
            sql.update(deleteTenancySql, statement -> bind(statement, tenancy.plot()));
            sql.update(insertTenancySql, statement -> {
                bind(statement, tenancy.plot());
                statement.setString(4, tenancy.tenant().toString());
                statement.setString(5, tenancy.owner().toString());
                statement.setLong(6, tenancy.from().toEpochMilli());
                statement.setLong(7, tenancy.until().toEpochMilli());
            });
        });
        tenancies.put(tenancy.plot(), tenancy);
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
