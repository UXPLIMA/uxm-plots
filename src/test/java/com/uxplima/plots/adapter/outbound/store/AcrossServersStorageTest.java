package com.uxplima.plots.adapter.outbound.store;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import com.uxplima.plots.bootstrap.SchemaMigrations;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.across.Handoff;
import com.uxplima.uxmlib.storage.sql.Database;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Two servers sharing one database agree on where each world is, and a player's journey is read once, on arrival.
 *
 * <p>This store exists to be read by a server other than the one that wrote it, so it is tested that way: two
 * instances over the same file, each standing for one server of the estate. A world one server claims has to be
 * found by the other, a world that moved has to be found where it went, a server that stopped saying anything has
 * to stop being sent players, and a note left for an arriving player has to act once and never again.
 */
final class AcrossServersStorageTest {

    private static final Instant NOW = Instant.ofEpochMilli(1_758_000_000_000L);
    private static final Duration STALE = Duration.ofMinutes(2);

    @TempDir
    Path folder;

    private Database database;

    @BeforeEach
    void setUp() {
        database = Database.builder()
                .poolName("plots-across-test")
                .jdbcUrl("jdbc:sqlite:" + folder.resolve("plots.db"))
                .maxPoolSize(1)
                .build();
        SchemaMigrations.apply(database, getClass().getClassLoader());
    }

    @AfterEach
    void tearDown() {
        database.close();
    }

    @Test
    @DisplayName("a world one server claims is found by another, and a world that moved is found where it went")
    void theOtherServerFindsTheWorlds() {
        SqlAcrossServers lobby = server(NOW);
        SqlAcrossServers survival = server(NOW);

        lobby.hereIAm("lobby", List.of("creative", "contest"));
        survival.hereIAm("survival", List.of("contest"));
        SqlAcrossServers joining = server(NOW);
        joining.load();

        assertThat(joining.whoHas("creative")).contains("lobby");
        assertThat(joining.whoHas("contest"))
                .describedAs("the last server to say so is the one that has it")
                .contains("survival");
        assertThat(joining.worldsKnown()).isEqualTo(2);
    }

    @Test
    @DisplayName("a server that stopped saying where it is stops being sent players")
    void aSilentServerGoesStale() {
        server(NOW).hereIAm("lobby", List.of("creative"));
        SqlAcrossServers later = server(NOW.plus(STALE).plusSeconds(1));
        later.load();

        assertThat(later.whoHas("creative")).isEmpty();
        assertThat(later.worldsKnown()).isZero();
    }

    @Test
    @DisplayName("a player on their way is met by the other server once, and the note is gone after")
    void aJourneyIsReadOnce() {
        Handoff journey = new Handoff(UUID.randomUUID(), PlotId.of("creative", 3, -4), NOW);
        SqlAcrossServers leaving = server(NOW);
        SqlAcrossServers arriving = server(NOW);

        leaving.onTheirWay(journey);

        assertThat(arriving.arriving(journey.player())).contains(journey);
        assertThat(arriving.arriving(journey.player()))
                .describedAs("a note left behind would act again a week later")
                .isEmpty();
    }

    private SqlAcrossServers server(Instant now) {
        return new SqlAcrossServers(database, Clock.fixed(now, ZoneOffset.UTC), STALE);
    }
}
