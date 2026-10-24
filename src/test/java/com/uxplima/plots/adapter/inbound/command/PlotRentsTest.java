package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.store.SqlRentRepository;
import com.uxplima.plots.application.RentPlot;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.bootstrap.SchemaMigrations;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForRent;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.storage.sql.Backend;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * Renting a plot moves the money once, in the right order, and puts it back when the letting does not happen.
 *
 * <p>The owner is paid first and the tenancy is written only if they were. Every way that can go wrong has to
 * leave both of them holding what they held before: a tenant who cannot pay loses nothing, an owner who cannot be
 * paid leaves the tenant refunded, and a sign that came down while the money moved leaves the tenant refunded and
 * the owner's payment taken back. That last one once paid the owner twice out of nothing.
 */
final class PlotRentsTest {

    /** The store as the shipped file names it: a SQLite file and this plugin\'s own prefix. */
    private static final StorageSettings SHIPPED = new StorageSettings(
            Backend.SQLITE, "plots.db", "localhost", 0, "minecraft", "minecraft", "", "uxmplots_", 1, false);

    private static final PlotId PLOT = PlotId.of("creative", 3, 3);
    private static final CurrencyId COINS = new CurrencyId("coins");

    @TempDir
    Path folder;

    private final UUID owner = UUID.randomUUID();
    private final UUID tenantId = UUID.randomUUID();
    private final Player tenant = Mockito.mock(Player.class);
    private final Player landlord = Mockito.mock(Player.class);
    private final Wallets coins = new Wallets();

    private Database database;
    private SqlRentRepository rents;
    private RentPlot renting;
    private PlotRents commands;

    @BeforeEach
    void setUp() {
        database = SHIPPED.open(folder, "plots-test");
        SchemaMigrations.apply(SHIPPED, database, getClass().getClassLoader());
        rents = new SqlRentRepository(database, SHIPPED, NOPLogger.NOP_LOGGER);
        rents.load();
        PlotRepository plots = Mockito.mock(PlotRepository.class);
        Mockito.when(plots.find(Mockito.any())).thenReturn(Optional.empty());
        Mockito.when(plots.find(PLOT)).thenReturn(Optional.of(Plot.claimedBy(PLOT, owner, Instant.EPOCH)));
        renting = new RentPlot(plots, rents, Clock.systemUTC());
        Mockito.when(tenant.getUniqueId()).thenReturn(tenantId);
        Mockito.when(tenant.locale()).thenReturn(Locale.ENGLISH);
        Mockito.when(landlord.getUniqueId()).thenReturn(owner);
        Mockito.when(landlord.locale()).thenReturn(Locale.ENGLISH);
        Currencies currencies = new Currencies() {
            @Override
            public Optional<Currency> find(CurrencyId id) {
                return COINS.equals(id) ? Optional.of(coins) : Optional.empty();
            }

            @Override
            public Optional<Currency> preferred() {
                return Optional.of(coins);
            }
        };
        commands = new PlotRents(
                renting,
                currencies,
                Mockito.mock(PlayerDirectory.class),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                Mockito.mock(Server.class),
                new DirectScheduler(),
                NOPLogger.NOP_LOGGER);
        coins.hold(tenantId, "100");
    }

    @AfterEach
    void tearDown() {
        database.close();
    }

    @Test
    @DisplayName("a tenant who can pay pays the owner the price, and the plot is theirs for the period")
    void aLettingGoesThrough() {
        rents.saveOffer(offer("30"));

        commands.take(tenant, PLOT);

        assertThat(coins.of(tenantId)).isEqualTo("70");
        assertThat(coins.of(owner)).isEqualTo("30");
        assertThat(rents.tenancyOn(PLOT))
                .hasValueSatisfying(held -> assertThat(held.tenant()).isEqualTo(tenantId));
    }

    @Test
    @DisplayName("a tenant who cannot pay loses nothing, and the owner is paid nothing")
    void aTenantWhoCannotPay() {
        rents.saveOffer(offer("300"));

        commands.take(tenant, PLOT);

        assertThat(coins.of(tenantId)).isEqualTo("100");
        assertThat(coins.of(owner)).isEqualTo("0");
        assertThat(rents.tenancyOn(PLOT)).isEmpty();
    }

    @Test
    @DisplayName("an owner who cannot be paid leaves the tenant refunded and the plot not let")
    void anOwnerWhoCannotBePaid() {
        rents.saveOffer(offer("30"));
        coins.refusing = owner;

        commands.take(tenant, PLOT);

        assertThat(coins.of(tenantId)).isEqualTo("100");
        assertThat(coins.of(owner)).isEqualTo("0");
        assertThat(rents.tenancyOn(PLOT)).isEmpty();
    }

    @Test
    @DisplayName("a sign that came down while the money moved puts both of them back, and pays nobody twice")
    void aSignThatCameDownMeanwhile() {
        rents.saveOffer(offer("30"));
        coins.whenPaid = paid -> {
            if (paid.equals(owner)) {
                rents.removeOffer(PLOT);
            }
        };

        commands.take(tenant, PLOT);

        assertThat(coins.of(tenantId)).describedAs("the tenant refunded").isEqualTo("100");
        assertThat(coins.of(owner))
                .describedAs("the owner's payment taken back")
                .isEqualTo("0");
        assertThat(rents.tenancyOn(PLOT)).isEmpty();
    }

    @Test
    @DisplayName("a sign goes up only at a price and a period that can be read, in a currency that exists")
    void aSignIsReadBeforeItGoesUp() {
        commands.offer(landlord, PLOT, "a lot", "coins", "7");
        commands.offer(landlord, PLOT, "-5", "coins", "7");
        commands.offer(landlord, PLOT, "20", "shells", "7");
        commands.offer(landlord, PLOT, "20", "coins", "0");
        assertThat(rents.offerOn(PLOT))
                .describedAs("none of those four put a sign up")
                .isEmpty();

        commands.offer(landlord, PLOT, "20", "coins", "7");

        assertThat(rents.offerOn(PLOT)).hasValueSatisfying(sign -> {
            assertThat(sign.price()).isEqualTo(new Money(COINS, new BigDecimal("20")));
            assertThat(sign.period()).isEqualTo(Duration.ofDays(7));
        });
    }

    @Test
    @DisplayName("a price with no currency written is in the server's own money, not in money called nothing")
    void noCurrencyIsTheServersOwn() {
        commands.offer(landlord, PLOT, "20", "", "7");

        assertThat(rents.offerOn(PLOT))
                .hasValueSatisfying(sign -> assertThat(sign.price()).isEqualTo(new Money(COINS, new BigDecimal("20"))));
    }

    @Test
    @DisplayName("rent 20 7 is twenty for seven days, not twenty in a currency called 7")
    void aNumberWhereTheCurrencyGoesIsThePeriod() {
        commands.offer(landlord, PLOT, "20", "7", "");

        assertThat(rents.offerOn(PLOT)).hasValueSatisfying(sign -> {
            assertThat(sign.price()).isEqualTo(new Money(COINS, new BigDecimal("20")));
            assertThat(sign.period()).isEqualTo(Duration.ofDays(7));
        });
    }

    private ForRent offer(String price) {
        return new ForRent(PLOT, owner, new Money(COINS, new BigDecimal(price)), Duration.ofDays(7), Instant.now());
    }

    /** A balance per player, refusing one account on request and telling the test when somebody is paid. */
    private static final class Wallets implements Currency {

        private final Map<UUID, BigDecimal> held = new HashMap<>();

        @Nullable UUID refusing;

        java.util.function.Consumer<UUID> whenPaid = paid -> {};

        void hold(UUID player, String amount) {
            held.put(player, new BigDecimal(amount));
        }

        String of(UUID player) {
            return held.getOrDefault(player, BigDecimal.ZERO)
                    .stripTrailingZeros()
                    .toPlainString();
        }

        @Override
        public CurrencyId id() {
            return COINS;
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public boolean paysOffline() {
            return true;
        }

        @Override
        public boolean isWhole() {
            return false;
        }

        @Override
        public Money balanceOf(UUID player) {
            return new Money(COINS, held.getOrDefault(player, BigDecimal.ZERO));
        }

        @Override
        public boolean take(UUID player, Money amount) {
            BigDecimal before = held.getOrDefault(player, BigDecimal.ZERO);
            if (before.compareTo(amount.amount()) < 0) {
                return false;
            }
            held.put(player, before.subtract(amount.amount()));
            return true;
        }

        @Override
        public boolean give(UUID player, Money amount) {
            if (player.equals(refusing)) {
                return false;
            }
            held.merge(player, amount.amount(), BigDecimal::add);
            whenPaid.accept(player);
            return true;
        }
    }
}
