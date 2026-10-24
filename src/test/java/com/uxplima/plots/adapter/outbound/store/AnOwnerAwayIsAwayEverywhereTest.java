package com.uxplima.plots.adapter.outbound.store;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;

import com.uxplima.plots.bootstrap.SchemaMigrations;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import com.uxplima.uxmlib.storage.testing.EveryBackend;
import com.uxplima.uxmlib.storage.testing.RealDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.slf4j.helpers.NOPLogger;

/**
 * A player last seen on one server of a network is seen by every other, and the expiry asks the network.
 *
 * <p>A second server, sharing the first's table, told a player who had played on the first a minute earlier that
 * their plots had been marked, because that server had never seen them and read them as away since the start of
 * time. A server releasing on its own would have taken the plots.
 */
@SuppressWarnings("NullAway.Init") // every field is set by open(), which every test calls first
final class AnOwnerAwayIsAwayEverywhereTest {

    private static final Path MODULE =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "bootstrap", "PluginModule.java");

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
    @DisplayName("a join written on one server is read by another, and the later of two moments is kept")
    void oneServerHearsAnother(RealDatabase real) {
        open(real);
        UUID player = UUID.randomUUID();
        Instant yesterday = Instant.parse("2026-09-23T12:00:00Z");
        Instant today = Instant.parse("2026-09-24T12:00:00Z");
        SqlLastSeen alpha = new SqlLastSeen(database, storage, NOPLogger.NOP_LOGGER);
        SqlLastSeen beta = new SqlLastSeen(database, storage, NOPLogger.NOP_LOGGER);
        beta.load();
        assertThat(beta.of(player)).isEmpty();

        alpha.seen(player, today);
        alpha.seen(player, yesterday);
        beta.load();

        assertThat(beta.of(player)).contains(today);
    }

    @EveryBackend
    @DisplayName("one player's row is read at once, for a player who left one server and joined another a moment later")
    void oneRowIsReadAtLogin(RealDatabase real) {
        open(real);
        UUID player = UUID.randomUUID();
        Instant now = Instant.parse("2026-09-24T12:00:00Z");
        SqlLastSeen beta = new SqlLastSeen(database, storage, NOPLogger.NOP_LOGGER);
        beta.load();
        new SqlLastSeen(database, storage, NOPLogger.NOP_LOGGER).seen(player, now);

        beta.refresh(player);

        assertThat(beta.of(player)).contains(now);
    }

    @EveryBackend
    @DisplayName("the expiry reads when a player was last seen anywhere, and only one place reads the server alone")
    void theExpiryAsksTheNetwork(RealDatabase real) throws IOException {
        open(real);
        String module = Files.readString(MODULE, StandardCharsets.UTF_8);

        assertThat(module.split("getLastSeen\\(\\)", -1))
                .describedAs("the server's own record is read in one place, where it is joined with the network's")
                .hasSize(2);
        assertThat(module.split("this::lastSeenAnywhere", -1))
                .describedAs("both the expiry and its notices ask the network")
                .hasSize(3);
    }
}
