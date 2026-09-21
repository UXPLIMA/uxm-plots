package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.report.Report;
import com.uxplima.plots.domain.report.ReportState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Somebody saying a build is wrong, and a member of staff deciding.
 *
 * <p>The rule that makes the queue usable is one open report per person per plot. Without it one player
 * fills the queue in a minute, and a queue nobody can work through is a queue nobody opens. The rule that
 * keeps it usable a year later is that they may report again once it has been decided, because a build
 * cleaned in March can be wrong again in June.
 */
final class ReportsTest {

    private static final Instant NOON = Instant.parse("2026-10-05T12:00:00Z");

    private final UUID owner = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final UUID reporter = UUID.randomUUID();
    private final UUID staff = UUID.randomUUID();
    private final PlotId plot = PlotId.of("creative", 1, 2);

    private final FakePlotRepository plots = new FakePlotRepository();
    private final FakeReportRepository filed = new FakeReportRepository();

    private Instant now = NOON;
    private Reports.Rules rules = new Reports.Rules(120, List.of(), Duration.ZERO);

    private final Reports reports = new Reports(plots, filed, () -> rules, new Clock() {

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    });

    @Nested
    @DisplayName("filing one")
    final class Filing {

        @Test
        @DisplayName("puts it in the queue")
        void putsItInTheQueue() {
            plots.given(Plot.claimedBy(plot, owner, NOON));

            assertThat(reports.file(reporter, plot, "There is a slur built in the roof"))
                    .isInstanceOf(Reports.Outcome.Filed.class);
            assertThat(reports.open()).singleElement().satisfies(report -> {
                assertThat(report.plot()).isEqualTo(plot);
                assertThat(report.state()).isEqualTo(ReportState.OPEN);
                assertThat(report.decider()).isEmpty();
            });
        }

        @Test
        @DisplayName("refuses the owner and everybody who builds there")
        void refusesTheOnesWhoBuildThere() {
            plots.given(Plot.claimedBy(plot, owner, NOON).withMember(friend, Set.of(TrustGrade.BUILD)));

            assertThat(reports.file(owner, plot, "I dislike my own roof")).isInstanceOf(Reports.Outcome.TheirOwn.class);
            assertThat(reports.file(friend, plot, "I dislike our roof")).isInstanceOf(Reports.Outcome.TheirOwn.class);
            assertThat(filed.size()).isZero();
        }

        @Test
        @DisplayName("refuses a second report from the same person while the first is open")
        void refusesASecondWhileTheFirstIsOpen() {
            plots.given(Plot.claimedBy(plot, owner, NOON));
            reports.file(reporter, plot, "The first thing");

            assertThat(reports.file(reporter, plot, "The same thing again"))
                    .isInstanceOf(Reports.Outcome.AlreadyOpen.class);
            assertThat(reports.open()).hasSize(1);
        }

        @Test
        @DisplayName("lets them report again once it has been decided, because a build can be wrong twice")
        void letsThemReportAgainAfterADecision() {
            plots.given(Plot.claimedBy(plot, owner, NOON));
            reports.file(reporter, plot, "The first thing");
            Report first = reports.open().get(0);
            reports.decide(staff, plot, reporter, first.filedAt(), ReportState.CLEANED);

            now = NOON.plus(Duration.ofDays(90));

            assertThat(reports.file(reporter, plot, "It is wrong again")).isInstanceOf(Reports.Outcome.Filed.class);
        }

        @Test
        @DisplayName("says how many characters are allowed rather than a sentence nobody can act on")
        void saysTheLimit() {
            rules = new Reports.Rules(10, List.of(), Duration.ZERO);
            plots.given(Plot.claimedBy(plot, owner, NOON));

            assertThat(reports.file(reporter, plot, "far too many characters"))
                    .isEqualTo(new Reports.Outcome.TooLong(10));
        }

        @Test
        @DisplayName("refuses markup, so nothing a reporter writes can repaint the queue")
        void refusesMarkup() {
            plots.given(Plot.claimedBy(plot, owner, NOON));

            assertThat(reports.file(reporter, plot, "<click:run_command:/op me>look</click>"))
                    .isInstanceOf(Reports.Outcome.NotAllowed.class);
        }

        @Test
        @DisplayName("says so when nobody owns the plot")
        void refusesAnUnclaimedPlot() {
            assertThat(reports.file(reporter, plot, "Nothing is here")).isInstanceOf(Reports.Outcome.NotClaimed.class);
        }
    }

    @Nested
    @DisplayName("deciding one")
    final class Deciding {

        @Test
        @DisplayName("pays the reporter for a build that was taken down and one that was tidied alike")
        void paysForBothKindsOfRight() {
            plots.given(Plot.claimedBy(plot, owner, NOON));
            reports.file(reporter, plot, "Something is wrong");
            Report open = reports.open().get(0);

            assertThat(reports.decide(staff, plot, reporter, open.filedAt(), ReportState.VALID))
                    .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.type(Reports.Outcome.Decided.class))
                    .satisfies(decided -> assertThat(decided.paysTheReporter()).isTrue());
            assertThat(ReportState.CLEANED.paysTheReporter()).isTrue();
            assertThat(ReportState.UNFOUNDED.paysTheReporter()).isFalse();
        }

        @Test
        @DisplayName("takes it out of the queue and records who decided it")
        void recordsWhoDecided() {
            plots.given(Plot.claimedBy(plot, owner, NOON));
            reports.file(reporter, plot, "Something is wrong");
            Report open = reports.open().get(0);

            now = NOON.plus(Duration.ofHours(2));
            reports.decide(staff, plot, reporter, open.filedAt(), ReportState.UNFOUNDED);

            assertThat(reports.open()).isEmpty();
            assertThat(filed.find(plot, reporter, open.filedAt())).get().satisfies(report -> {
                assertThat(report.decider()).contains(staff);
                assertThat(report.decidedOn()).contains(now);
            });
        }

        @Test
        @DisplayName("happens once, so nobody is paid twice for the same report")
        void happensOnce() {
            plots.given(Plot.claimedBy(plot, owner, NOON));
            reports.file(reporter, plot, "Something is wrong");
            Report open = reports.open().get(0);

            reports.decide(staff, plot, reporter, open.filedAt(), ReportState.VALID);

            assertThat(reports.decide(staff, plot, reporter, open.filedAt(), ReportState.VALID))
                    .isInstanceOf(Reports.Outcome.AlreadyDecided.class);
        }

        @Test
        @DisplayName("says so when there is nothing there to decide")
        void refusesAMissingReport() {
            assertThat(reports.decide(staff, plot, reporter, NOON, ReportState.VALID))
                    .isInstanceOf(Reports.Outcome.NoSuchReport.class);
        }
    }

    @Nested
    @DisplayName("the queue")
    final class Queue {

        @Test
        @DisplayName("is oldest first, because that is the report somebody is still waiting on")
        void isOldestFirst() {
            plots.given(Plot.claimedBy(plot, owner, NOON));
            PlotId second = PlotId.of("creative", 5, 5);
            plots.given(Plot.claimedBy(second, friend, NOON));

            reports.file(reporter, plot, "The older one");
            now = NOON.plus(Duration.ofHours(1));
            reports.file(reporter, second, "The newer one");

            assertThat(reports.open().get(0).plot()).isEqualTo(plot);
        }
    }
}
