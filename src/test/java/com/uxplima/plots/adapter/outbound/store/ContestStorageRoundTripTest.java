package com.uxplima.plots.adapter.outbound.store;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.bootstrap.SchemaMigrations;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Stars;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestResult;
import com.uxplima.plots.domain.contest.ContestVote;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import com.uxplima.uxmlib.storage.testing.EveryBackend;
import com.uxplima.uxmlib.storage.testing.RealDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.slf4j.helpers.NOPLogger;

/**
 * A contest's entries, votes and results come back from the disk exactly as they went in.
 *
 * <p>A contest runs for days and a server restarts in the middle of one. An entry that lost its team, a vote that
 * lost a category or the jury mark, or a place that lost the fraction of its score would each change who won, and
 * nobody would see it happen: the standing would simply read differently after the restart. Each store is written
 * through one instance and read through a second that shares nothing with it but the file.
 */
@SuppressWarnings("NullAway.Init") // every field is set by open(), which every test calls first
final class ContestStorageRoundTripTest {

    private static final String CONTEST = "spring-build-off";
    private static final Instant WHEN = Instant.ofEpochMilli(1_758_000_000_000L);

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
    @DisplayName("a team entry and a lone entry come back with their builders, their name and who entered them")
    void theEntriesSurviveARestart(RealDatabase real) {
        open(real);
        UUID entrant = UUID.randomUUID();
        ContestEntry team = ContestEntry.team(
                CONTEST, PlotId.of("contest", 0, 0), Set.of(entrant, UUID.randomUUID()), "Harbour Crew", entrant, WHEN);
        ContestEntry alone = ContestEntry.alone(CONTEST, PlotId.of("contest", 1, 0), UUID.randomUUID(), WHEN);
        SqlContestEntryRepository writing = new SqlContestEntryRepository(database, storage, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.save(team);
        writing.save(alone);
        SqlContestEntryRepository reading = new SqlContestEntryRepository(database, storage, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.of(CONTEST)).containsExactlyInAnyOrder(team, alone);
    }

    @EveryBackend
    @DisplayName("an owed prize comes back to the server its winner joins, in full, once")
    void anOwedPrizeIsTakenOnce(RealDatabase real) {
        open(real);
        UUID winner = UUID.randomUUID();
        com.uxplima.plots.domain.Money diamonds = new com.uxplima.plots.domain.Money(
                new com.uxplima.plots.domain.CurrencyId("diamonds"), new java.math.BigDecimal("32.50"));
        com.uxplima.plots.domain.Money coins = new com.uxplima.plots.domain.Money(
                new com.uxplima.plots.domain.CurrencyId("coins"), java.math.BigDecimal.TEN);
        SqlOwedRewards writing = new SqlOwedRewards(database, storage, NOPLogger.NOP_LOGGER);
        writing.owe(new com.uxplima.plots.application.port.OwedRewards.Owed(winner, diamonds, CONTEST, 1));
        writing.owe(new com.uxplima.plots.application.port.OwedRewards.Owed(winner, coins, CONTEST, 1));
        writing.owe(new com.uxplima.plots.application.port.OwedRewards.Owed(UUID.randomUUID(), coins, CONTEST, 2));

        // A second instance, as another server of the network would be: nothing is read from a copy in memory.
        SqlOwedRewards joiningServer = new SqlOwedRewards(database, storage, NOPLogger.NOP_LOGGER);

        assertThat(joiningServer.takeAll(winner))
                .containsExactlyInAnyOrder(
                        new com.uxplima.plots.application.port.OwedRewards.Owed(winner, diamonds, CONTEST, 1),
                        new com.uxplima.plots.application.port.OwedRewards.Owed(winner, coins, CONTEST, 1));
        assertThat(joiningServer.takeAll(winner))
                .describedAs("taken off as it is read, so a second join pays nothing twice")
                .isEmpty();
    }

    @EveryBackend
    @DisplayName("a jury vote comes back with every category it scored and the mark that it was the jury's")
    void theVotesSurviveARestart(RealDatabase real) {
        open(real);
        UUID judge = UUID.randomUUID();
        PlotId plot = PlotId.of("contest", 0, 0);
        ContestVote vote = new ContestVote(
                CONTEST, plot, judge, Map.of("theme", new Stars(4), "detail", new Stars(2)), WHEN, true);
        SqlContestVoteRepository writing = new SqlContestVoteRepository(database, storage, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.save(vote);
        SqlContestVoteRepository reading = new SqlContestVoteRepository(database, storage, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.by(CONTEST, plot, judge)).contains(vote);
    }

    @EveryBackend
    @DisplayName("the places come back in order, with the team, the score to its fraction and the vote count")
    void theResultsSurviveARestart(RealDatabase real) {
        open(real);
        UUID first = UUID.randomUUID();
        List<ContestResult> places = List.of(
                new ContestResult(
                        CONTEST,
                        1,
                        PlotId.of("contest", 0, 0),
                        Set.of(first, UUID.randomUUID()),
                        "Harbour Crew",
                        4.25d,
                        12,
                        WHEN),
                new ContestResult(
                        CONTEST, 2, PlotId.of("contest", 1, 0), Set.of(UUID.randomUUID()), null, 3.5d, 9, WHEN));
        SqlContestResultRepository writing = new SqlContestResultRepository(database, storage, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.save(places);
        SqlContestResultRepository reading = new SqlContestResultRepository(database, storage, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.of(CONTEST)).containsExactlyElementsOf(places);
    }

    @EveryBackend
    @DisplayName("a contest that repeats keeps every run, each with its own first place and its own builders")
    void everyRunIsKept(RealDatabase real) {
        open(real);
        UUID lastWeek = UUID.randomUUID();
        UUID thisWeek = UUID.randomUUID();
        ContestResult earlier =
                new ContestResult(CONTEST, 1, PlotId.of("contest", 0, 0), Set.of(lastWeek), null, 4.0d, 3, WHEN);
        ContestResult later = new ContestResult(
                CONTEST,
                1,
                PlotId.of("contest", 1, 0),
                Set.of(thisWeek),
                null,
                4.5d,
                5,
                WHEN.plus(java.time.Duration.ofDays(7)));
        SqlContestResultRepository writing = new SqlContestResultRepository(database, storage, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.save(List.of(earlier));
        // The second run's first place: it collided with the first run's, the insert failed, and the sweep threw
        // every minute from then on with nobody announced or paid.
        writing.save(List.of(later));
        assertThat(writing.of(CONTEST))
                .describedAs("held in memory, the first run is not replaced by the second")
                .containsExactly(earlier, later);

        SqlContestResultRepository reading = new SqlContestResultRepository(database, storage, NOPLogger.NOP_LOGGER);
        reading.load();
        assertThat(reading.of(CONTEST)).containsExactly(earlier, later);
        assertThat(reading.settled(CONTEST, WHEN.plus(java.time.Duration.ofDays(6))))
                .isTrue();
        assertThat(reading.settled(CONTEST, WHEN.plus(java.time.Duration.ofDays(8))))
                .isFalse();
    }
}
