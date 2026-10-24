package com.uxplima.plots.adapter.outbound.store;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.application.port.OwedRewards;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

/**
 * Keeps owed contest prizes in SQL, and reads them from there every time.
 *
 * <p>Not held in memory like the other stores. A winner may come back on another server of the network, and the
 * server they join is the one that pays them, so the rows it reads have to be the database's and not a copy one
 * server took at boot. It is read once per join of somebody who might be owed, which is rare.
 */
public final class SqlOwedRewards implements OwedRewards {

    private final String insertSql;
    private final String selectOneSql;
    private final String deleteOneSql;

    private final Database database;
    private final Logger logger;

    public SqlOwedRewards(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.insertSql = "INSERT INTO " + storage.table("owed_reward")
                + " (player_id, contest, place, currency, amount, owed_at) VALUES (?, ?, ?, ?, ?, ?)";
        this.selectOneSql =
                "SELECT contest, place, currency, amount FROM " + storage.table("owed_reward") + " WHERE player_id = ?";
        this.deleteOneSql = "DELETE FROM " + storage.table("owed_reward") + " WHERE player_id = ?";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    @Override
    public void owe(Owed owed) {
        Objects.requireNonNull(owed, "owed");
        database.inTransaction(sql -> sql.update(insertSql, statement -> {
            statement.setString(1, owed.player().toString());
            statement.setString(2, owed.contest());
            statement.setInt(3, owed.place());
            statement.setString(4, owed.amount().currency().id());
            statement.setString(5, owed.amount().amount().toPlainString());
            statement.setLong(6, System.nanoTime());
        }));
        logger.info(
                "event=reward_owed contest={} place={} player={} amount={}",
                owed.contest(),
                owed.place(),
                owed.player(),
                owed.amount());
    }

    @Override
    public List<Owed> takeAll(UUID player) {
        Objects.requireNonNull(player, "player");
        List<Owed> taken = new ArrayList<>();
        // Read and removed in one transaction, so two joins racing on two servers cannot both pay one row.
        database.inTransaction(sql -> {
            sql.query(selectOneSql, statement -> statement.setString(1, player.toString()), row -> {
                java.util.Optional<CurrencyId> currency = CurrencyId.parse(row.getString("currency"));
                BigDecimal amount = amountOf(row.getString("amount"));
                if (currency.isEmpty() || amount == null) {
                    logger.warn("event=owed_reward_unreadable player={} contest={}", player, row.getString("contest"));
                    return player;
                }
                taken.add(new Owed(
                        player, new Money(currency.get(), amount), row.getString("contest"), row.getInt("place")));
                return player;
            });
            sql.update(deleteOneSql, statement -> statement.setString(1, player.toString()));
        });
        return List.copyOf(taken);
    }

    private static @org.jspecify.annotations.Nullable BigDecimal amountOf(String written) {
        try {
            return new BigDecimal(written);
        } catch (NumberFormatException notAnAmount) {
            return null;
        }
    }
}
