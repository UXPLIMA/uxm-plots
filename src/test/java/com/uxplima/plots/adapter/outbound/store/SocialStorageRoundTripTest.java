package com.uxplima.plots.adapter.outbound.store;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.uxplima.plots.bootstrap.SchemaMigrations;
import com.uxplima.plots.domain.NoteText;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.gallery.Featured;
import com.uxplima.plots.domain.gallery.Showcase;
import com.uxplima.plots.domain.report.Report;
import com.uxplima.plots.domain.report.ReportState;
import com.uxplima.plots.domain.social.Follow;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.storage.sql.Database;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.helpers.NOPLogger;

/**
 * A follow, a visit, a place on the gallery wall, a report and the slots a player bought come back as they went in.
 *
 * <p>These are the stores between players: who hears about whom, who has been where, what staff put on the wall,
 * what somebody reported and what staff decided about it. A mute that came back unmuted, a pinned build that fell
 * off the wall, or a decided report that came back open and was paid twice would each be a restart undoing
 * something a person did on purpose. Each store is written through one instance and read through a second that
 * shares nothing with it but the file.
 */
final class SocialStorageRoundTripTest {

    private static final PlotId PLOT = PlotId.of("creative", -1, 8);
    private static final Instant WHEN = Instant.ofEpochMilli(1_758_000_000_000L);

    @TempDir
    Path folder;

    private Database database;

    @BeforeEach
    void setUp() {
        database = Database.builder()
                .poolName("plots-social-test")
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
    @DisplayName("a muted follow comes back muted, with when it started")
    void aFollowSurvivesARestart() {
        Follow muted = new Follow(UUID.randomUUID(), UUID.randomUUID(), WHEN, true);
        SqlFollowRepository writing = new SqlFollowRepository(database, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.save(muted);
        SqlFollowRepository reading = new SqlFollowRepository(database, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.find(muted.follower(), muted.builder())).contains(muted);
    }

    @Test
    @DisplayName("a visitor who came twice comes back as one visitor, last seen the second time")
    void aVisitSurvivesARestart() {
        UUID visitor = UUID.randomUUID();
        SqlVisitRepository writing = new SqlVisitRepository(database, new DirectScheduler(), NOPLogger.NOP_LOGGER);
        writing.load();

        writing.record(PLOT, visitor, WHEN);
        writing.record(PLOT, visitor, WHEN.plus(Duration.ofHours(3)));
        SqlVisitRepository reading = new SqlVisitRepository(database, new DirectScheduler(), NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.visitorsOf(PLOT)).isOne();
        assertThat(reading.lastVisit(PLOT, visitor)).contains(WHEN.plus(Duration.ofHours(3)));
    }

    @Test
    @DisplayName("a build pinned for good and a build sponsored for a week are both still on the wall")
    void theWallSurvivesARestart() {
        Featured pinned = new Featured(PLOT, Showcase.PINNED, UUID.randomUUID(), WHEN, Featured.FOREVER);
        Featured sponsored = new Featured(
                PlotId.of("creative", 2, 2),
                Showcase.SPONSORED,
                UUID.randomUUID(),
                WHEN,
                WHEN.plus(Duration.ofDays(7)));
        SqlFeaturedRepository writing = new SqlFeaturedRepository(database, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.put(pinned);
        writing.put(sponsored);
        SqlFeaturedRepository reading = new SqlFeaturedRepository(database, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.all()).containsExactlyInAnyOrder(pinned, sponsored);
    }

    @Test
    @DisplayName("an open report comes back open, and a decided one comes back decided, by whom and when")
    void theReportsSurviveARestart() {
        Report open = Report.filed(PLOT, UUID.randomUUID(), reason("Griefed the lighthouse"), WHEN);
        Report decided = Report.filed(PLOT, UUID.randomUUID(), reason("Lava on the road"), WHEN.plusSeconds(30))
                .decided(ReportState.VALID, UUID.randomUUID(), WHEN.plus(Duration.ofHours(1)));
        SqlReportRepository writing = new SqlReportRepository(database, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.save(open);
        writing.save(decided);
        SqlReportRepository reading = new SqlReportRepository(database, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.find(PLOT, open.reporter(), open.filedAt())).contains(open);
        assertThat(reading.find(PLOT, decided.reporter(), decided.filedAt()))
                .describedAs("decided, so it is neither on the open list nor paid a second time")
                .contains(decided);
    }

    @Test
    @DisplayName("slots bought on two occasions come back as their sum")
    void theSlotsSurviveARestart() {
        UUID player = UUID.randomUUID();
        SqlSlotRepository writing = new SqlSlotRepository(database, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.add(player, 2);
        writing.add(player, 3);
        SqlSlotRepository reading = new SqlSlotRepository(database, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.of(player)).isEqualTo(5);
    }

    private static NoteText reason(String raw) {
        return NoteText.of(raw, 120, List.of());
    }
}
