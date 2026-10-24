package com.uxplima.plots.adapter.outbound.store;

import static org.assertj.core.api.Assertions.assertThat;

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
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import com.uxplima.uxmlib.storage.testing.EveryBackend;
import com.uxplima.uxmlib.storage.testing.RealDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;

/**
 * Two servers sharing one database agree on where each world is, and a player's journey is read once, on arrival.
 *
 * <p>This store exists to be read by a server other than the one that wrote it, so it is tested that way: two
 * instances over the same file, each standing for one server of the estate. A world one server claims has to be
 * found by the other, a world that moved has to be found where it went, a server that stopped saying anything has
 * to stop being sent players, and a note left for an arriving player has to act once and never again.
 */
@SuppressWarnings("NullAway.Init") // every field is set by open(), which every test calls first
final class AcrossServersStorageTest {

    private static final Instant NOW = Instant.ofEpochMilli(1_758_000_000_000L);
    private static final Duration STALE = Duration.ofMinutes(2);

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
    @DisplayName("a world one server claims is found by another, and a world that moved is found where it went")
    void theOtherServerFindsTheWorlds(RealDatabase real) {
        open(real);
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

    @EveryBackend
    @DisplayName("a server that stopped saying where it is stops being sent players")
    void aSilentServerGoesStale(RealDatabase real) {
        open(real);
        server(NOW).hereIAm("lobby", List.of("creative"));
        SqlAcrossServers later = server(NOW.plus(STALE).plusSeconds(1));
        later.load();

        assertThat(later.whoHas("creative")).isEmpty();
        assertThat(later.worldsKnown()).isZero();
    }

    @EveryBackend
    @DisplayName("a player on their way is met by the other server once, and the note is gone after")
    void aJourneyIsReadOnce(RealDatabase real) {
        open(real);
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
        return new SqlAcrossServers(database, storage, Clock.fixed(now, ZoneOffset.UTC), STALE);
    }
}
