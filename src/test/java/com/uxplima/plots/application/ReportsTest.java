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
 * <p>Requirement seventy nine: a player reports the plot they stand in, with a reason, and the same player
 * cannot report the same plot twice while the report is open. Without that one player fills the queue in a
 * minute, and a queue nobody can work through is a queue nobody opens. The rule that keeps it usable a
 * year later is that they may report again once it has been decided, because a build cleaned in March can
 * be wrong again in June.
 *
 * <p><b>And there is a wait between reports, which for a long time there was not.</b> One open report per
 * plot says nothing about somebody walking down a road filing one report per plot, which is the same queue
 * full of the same person, and a report found to be right pays its reporter. The wait was read out of the
 * file, carried in the rules, written about in the shipped comment, and asked of nothing.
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

    @Test
    @DisplayName("a merged build is reported once, whichever square the report comes from")
    void aMergeIsReportedOnce() {
        PlotId member = PlotId.of("creative", 2, 2);
        plots.given(Plot.claimedBy(plot, owner, NOON));
        plots.merge(member, plot);

        reports.file(reporter, member, "There is a slur built in the roof");

        assertThat(reports.file(reporter, plot, "There is a slur built in the roof"))
                .describedAs("one report open against one build, not one per square")
                .isInstanceOf(Reports.Outcome.AlreadyOpen.class);
    }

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
        @DisplayName("makes them wait before the next one, whatever plot it is about")
        void makesThemWaitBeforeTheNextPlot() {
            rules = new Reports.Rules(120, List.of(), Duration.ofMinutes(5L));
            PlotId next = PlotId.of("creative", 2, 2);
            plots.given(Plot.claimedBy(plot, owner, NOON));
            plots.given(Plot.claimedBy(next, owner, NOON));
            reports.file(reporter, plot, "Something is wrong here");

            now = NOON.plus(Duration.ofMinutes(2L));

            // One open report per plot stops nothing here: this is a different plot. Somebody walking down
            // a road filing one per plot fills the queue on their own, and a report found to be right pays
            // them for it.
            assertThat(reports.file(reporter, next, "And here"))
                    .isEqualTo(new Reports.Outcome.TooSoon(Duration.ofMinutes(3L)));
            assertThat(reports.open()).hasSize(1);
        }

        @Test
        @DisplayName("lets them report again once the wait has passed")
        void letsThemReportAfterTheWait() {
            rules = new Reports.Rules(120, List.of(), Duration.ofMinutes(5L));
            PlotId next = PlotId.of("creative", 2, 2);
            plots.given(Plot.claimedBy(plot, owner, NOON));
            plots.given(Plot.claimedBy(next, owner, NOON));
            reports.file(reporter, plot, "Something is wrong here");

            now = NOON.plus(Duration.ofMinutes(5L));

            assertThat(reports.file(reporter, next, "And here")).isInstanceOf(Reports.Outcome.Filed.class);
        }

        @Test
        @DisplayName("says the wait rather than the length when both are true")
        void thewaitIsTheAnswerThatGoverns() {
            rules = new Reports.Rules(10, List.of(), Duration.ofMinutes(5L));
            PlotId next = PlotId.of("creative", 2, 2);
            plots.given(Plot.claimedBy(plot, owner, NOON));
            plots.given(Plot.claimedBy(next, owner, NOON));
            reports.file(reporter, plot, "short one");

            now = NOON.plus(Duration.ofMinutes(2L));

            // Both refusals are true and only one of them is the reason nothing can be sent. Told the
            // reason is too long, they shorten it, send it again, and are told to wait.
            assertThat(reports.file(reporter, next, "far too many characters"))
                    .isEqualTo(new Reports.Outcome.TooSoon(Duration.ofMinutes(3L)));
        }

        @Test
        @DisplayName("counts the wait from what they filed, so a refusal costs them nothing")
        void arefusalDoesNotStartTheWait() {
            rules = new Reports.Rules(10, List.of(), Duration.ofMinutes(5L));
            plots.given(Plot.claimedBy(plot, owner, NOON));

            assertThat(reports.file(reporter, plot, "far too many characters"))
                    .isEqualTo(new Reports.Outcome.TooLong(10));

            // Told the reason was too long and then made to wait five minutes to fix a typo is a plugin
            // arguing with somebody who is trying to help.
            rules = new Reports.Rules(120, List.of(), Duration.ofMinutes(5L));
            assertThat(reports.file(reporter, plot, "A reason that fits")).isInstanceOf(Reports.Outcome.Filed.class);
        }

        @Test
        @DisplayName("has no wait at all when the operator wrote none")
        void nowaitWhenItIsZero() {
            PlotId next = PlotId.of("creative", 2, 2);
            plots.given(Plot.claimedBy(plot, owner, NOON));
            plots.given(Plot.claimedBy(next, owner, NOON));
            reports.file(reporter, plot, "Something is wrong here");

            // Zero is off, the same way the guestbook's is. An operator who wants no wait should not have
            // to find a second switch.
            assertThat(reports.file(reporter, next, "And here")).isInstanceOf(Reports.Outcome.Filed.class);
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
        @DisplayName("is somebody else's than whoever filed it, or the reward is theirs to give themselves")
        void notByWhoeverFiledIt() {
            // A member of staff can report a plot like anybody else. Deciding their own report valid would pay
            // them its reward, and the wait between reports is the only thing that would slow it down.
            plots.given(Plot.claimedBy(plot, owner, NOON));
            reports.file(staff, plot, "Something is wrong");
            Report open = reports.open().get(0);

            assertThat(reports.decide(staff, plot, staff, open.filedAt(), ReportState.VALID))
                    .isInstanceOf(Reports.Outcome.YourOwnReport.class);
            assertThat(reports.open())
                    .describedAs("and it stays in the queue for somebody else")
                    .hasSize(1);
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
