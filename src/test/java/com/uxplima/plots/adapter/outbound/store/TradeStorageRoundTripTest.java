package com.uxplima.plots.adapter.outbound.store;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.bootstrap.SchemaMigrations;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import com.uxplima.plots.domain.sale.ForSale;
import com.uxplima.plots.domain.shop.Unlock;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import com.uxplima.uxmlib.storage.testing.EveryBackend;
import com.uxplima.uxmlib.storage.testing.RealDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.slf4j.helpers.NOPLogger;

/**
 * A sale, the tips a plot was given, what a player bought and a kept winner come back from the disk as they went in.
 *
 * <p>Every one of these is money or something money bought. A tip total that came back as the last tip alone, a
 * price that lost its pennies, an unlock the player paid for and no longer has, or a hall of fame place that lost
 * its team would each be the server quietly taking something back after a restart. Each store is written through
 * one instance and read through a second that shares nothing with it but the file.
 */
@SuppressWarnings("NullAway.Init") // every field is set by open(), which every test calls first
final class TradeStorageRoundTripTest {

    private static final PlotId PLOT = PlotId.of("creative", 7, 3);
    private static final Instant WHEN = Instant.ofEpochMilli(1_758_000_000_000L);
    private static final CurrencyId COINS = new CurrencyId("coins");
    private static final CurrencyId GEMS = new CurrencyId("gems");

    private Database database;
    private StorageSettings storage;

    private void open(RealDatabase real) {
        storage = real.settings();
        database = real.open();
        SchemaMigrations.apply(storage, database, getClass().getClassLoader());
    }

    @AfterEach
    void tearDown() {
        database.close();
    }

    @EveryBackend
    @DisplayName("a plot on sale comes back with its seller, its price to the penny and when it was listed")
    void aSaleSurvivesARestart(RealDatabase real) {
        open(real);
        ForSale sale = new ForSale(PLOT, UUID.randomUUID(), new Money(GEMS, new BigDecimal("1500.75")), WHEN);
        SqlSaleRepository writing = new SqlSaleRepository(database, storage, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.save(sale);
        SqlSaleRepository reading = new SqlSaleRepository(database, storage, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.of(PLOT)).contains(sale);
    }

    @EveryBackend
    @DisplayName("the tips come back as the running total in each currency, not as the last tip given")
    void theTipsSurviveARestart(RealDatabase real) {
        open(real);
        SqlTipRepository writing = new SqlTipRepository(database, storage, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.add(PLOT, new Money(COINS, new BigDecimal("5")));
        writing.add(PLOT, new Money(COINS, new BigDecimal("5")));
        writing.add(PLOT, new Money(GEMS, new BigDecimal("2.5")));
        SqlTipRepository reading = new SqlTipRepository(database, storage, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.of(PLOT))
                .containsExactlyInAnyOrder(
                        new Money(COINS, new BigDecimal("10")), new Money(GEMS, new BigDecimal("2.5")));
    }

    @EveryBackend
    @DisplayName("what a player bought is still theirs after a restart")
    void anUnlockSurvivesARestart(RealDatabase real) {
        open(real);
        UUID player = UUID.randomUUID();
        Unlock bought = new Unlock(player, "border", "gold", WHEN);
        SqlUnlockRepository writing = new SqlUnlockRepository(database, storage, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.save(bought);
        SqlUnlockRepository reading = new SqlUnlockRepository(database, storage, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.of(player)).containsExactly(bought);
        assertThat(reading.has(player, "border", "gold")).isTrue();
    }

    @EveryBackend
    @DisplayName("a kept winner comes back with its contest, its team, its score and the file behind it")
    void anArchivedBuildSurvivesARestart(RealDatabase real) {
        open(real);
        UUID builder = UUID.randomUUID();
        UUID partner = UUID.randomUUID();
        ArchivedBuild winner = new ArchivedBuild(
                "spring-build-off",
                "Spring Build-Off",
                1,
                PLOT,
                Set.of(builder, partner),
                "Harbour Crew",
                4.25d,
                WHEN,
                "spring-build-off-1.plotset");
        SqlArchiveRepository writing = new SqlArchiveRepository(database, storage, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.keep(winner);
        SqlArchiveRepository reading = new SqlArchiveRepository(database, storage, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.at("spring-build-off", 1)).contains(winner);
    }
}
