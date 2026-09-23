package com.uxplima.plots.adapter.outbound.store;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.bootstrap.SchemaMigrations;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotListing;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.PlotTag;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.VisitPolicy;
import com.uxplima.plots.domain.merge.Merged;
import com.uxplima.plots.domain.personality.Kind;
import com.uxplima.uxmlib.storage.sql.Database;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.helpers.NOPLogger;

/**
 * Every migration runs on an empty database, and a plot comes back from the disk exactly as it went in.
 *
 * <p>The stores had no test that ever touched a database. A migration that does not run on a fresh server, or a
 * field the save forgets and the load cannot find, would be found by an operator after a restart, as a plot that
 * lost its members or its name. This opens a real SQLite file, runs the plugin's own migrations, and reads back
 * what it wrote through a second store that shares nothing with the first but the file.
 */
final class StorageRoundTripTest {

    @TempDir
    Path folder;

    private Database database;

    @BeforeEach
    void setUp() {
        database = Database.builder()
                .poolName("plots-test")
                .jdbcUrl("jdbc:sqlite:" + folder.resolve("plots.db"))
                .maxPoolSize(1)
                .build();
    }

    @AfterEach
    void tearDown() {
        database.close();
    }

    @Test
    @DisplayName("every migration runs on an empty database, and running them again changes nothing")
    void theMigrationsRun() {
        int applied = SchemaMigrations.apply(database, getClass().getClassLoader());

        assertThat(applied)
                .describedAs("a fresh server runs every migration the plugin ships")
                .isPositive();
        assertThat(SchemaMigrations.apply(database, getClass().getClassLoader()))
                .describedAs("and a restart runs none of them twice")
                .isZero();
    }

    @Test
    @DisplayName("a plot with everything on it comes back from the disk exactly as it was saved")
    void aPlotSurvivesARestart() {
        SchemaMigrations.apply(database, getClass().getClassLoader());
        UUID owner = UUID.randomUUID();
        Plot dressed = Plot.claimedBy(PlotId.of("creative", -3, 5), owner, Instant.ofEpochMilli(1_758_000_000_000L))
                .renamedTo(PlotName.of("Lighthouse", 32))
                .withMember(UUID.randomUUID(), Set.of(TrustGrade.BUILD, TrustGrade.CONTAINER))
                .withBan(UUID.randomUUID())
                .withFlag(PlotFlag.PVP, Boolean.TRUE)
                .withFlag(PlotFlag.BREAK, Boolean.FALSE)
                .withListing(new PlotListing(VisitPolicy.TRUSTED, true, Set.of(new PlotTag("coastal"))));
        dressed = dressed.withPersonality(dressed.personality().with(Kind.HOLOGRAM, "gold"));
        SqlPlotRepository writing = new SqlPlotRepository(database, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.save(dressed);
        SqlPlotRepository reading = new SqlPlotRepository(database, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.find(dressed.id()))
                .describedAs("the owner, the name, the members, the bans, the flags, the listing and the look")
                .contains(dressed);
    }

    @Test
    @DisplayName("a merged group comes back from the disk with its root and every member")
    void aMergeSurvivesARestart() {
        SchemaMigrations.apply(database, getClass().getClassLoader());
        PlotId root = PlotId.of("creative", 0, 0);
        Merged group = new Merged(root, Set.of(root, PlotId.of("creative", 1, 0), PlotId.of("creative", 0, 1)));
        SqlMergeRepository writing = new SqlMergeRepository(database, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.save(group);
        SqlMergeRepository reading = new SqlMergeRepository(database, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.groupHolding(PlotId.of("creative", 0, 1))).contains(group);
    }
}
