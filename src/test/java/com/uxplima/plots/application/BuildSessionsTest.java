package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * An owner opening their plot for an hour, and the rights ending with it.
 *
 * <p>The case that carries the whole feature is the last one: when the clock passes, the guest may not
 * build, and nothing had to run for that to be true. A session whose expiry depended on a timer would have
 * a window where the rights outlive it, and that window is exactly where somebody breaks something.
 *
 * <p>The other case that matters is the one nothing else in this plugin can check: a session must never
 * touch the plot. A guest who ended up on the member list would be a person the owner has to remember to
 * remove, which is the thing sessions exist so nobody has to do.
 */
final class BuildSessionsTest {

    private static final Instant NOON = Instant.parse("2026-09-21T12:00:00Z");

    private final UUID owner = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final UUID guest = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final PlotId id = PlotId.of("creative", 1, 2);

    private final FakePlotRepository plots = new FakePlotRepository();

    private Instant now = NOON;
    private BuildSessions.Rules rules = new BuildSessions.Rules(Duration.ofHours(2), 8);

    private final BuildSessions sessions = new BuildSessions(plots, () -> rules, new Clock() {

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
    @DisplayName("a session opened on a merged build lets its guests build on every square of it")
    void aMergeIsOneSession() {
        PlotId member = PlotId.of("creative", 2, 2);
        plots.given(Plot.claimedBy(id, owner, NOON));
        plots.merge(member, id);

        sessions.open(owner, member, Duration.ofMinutes(30));
        sessions.join(guest, id);

        assertThat(sessions.admits(guest, id)).isTrue();
        assertThat(sessions.admits(guest, member))
                .describedAs("the square the session was opened from and the root are one build")
                .isTrue();
    }

    @Nested
    @DisplayName("opening one")
    final class Opening {

        @Test
        @DisplayName("is the owner's, and nobody else's")
        void isTheOwners() {
            plots.given(Plot.claimedBy(id, owner, NOON).withMember(friend, TrustGrade.ALL));

            assertThat(sessions.open(owner, id, Duration.ofMinutes(30)))
                    .isInstanceOf(BuildSessions.Outcome.Opened.class);
            assertThat(sessions.open(friend, id, Duration.ofMinutes(30)))
                    .isInstanceOf(BuildSessions.Outcome.NotYours.class);
        }

        @Test
        @DisplayName("is refused past the length the operator allows, which is the line against the trust list")
        void refusesOneTooLong() {
            plots.given(Plot.claimedBy(id, owner, NOON));

            assertThat(sessions.open(owner, id, Duration.ofDays(7)))
                    .isEqualTo(new BuildSessions.Outcome.TooLong(Duration.ofHours(2)));
            assertThat(sessions.running(id)).isEmpty();
        }

        @Test
        @DisplayName("replaces the one that was already running rather than standing beside it")
        void replacesTheOldOne() {
            plots.given(Plot.claimedBy(id, owner, NOON));
            sessions.open(owner, id, Duration.ofMinutes(30));
            sessions.join(guest, id);

            sessions.open(owner, id, Duration.ofMinutes(60));

            assertThat(sessions.running(id).orElseThrow().guests()).isEmpty();
            assertThat(sessions.running(id).orElseThrow().length()).isEqualTo(Duration.ofMinutes(60));
        }

        @Test
        @DisplayName("says so when nobody owns the plot")
        void refusesAnUnclaimedPlot() {
            assertThat(sessions.open(owner, id, Duration.ofMinutes(30)))
                    .isInstanceOf(BuildSessions.Outcome.NotClaimed.class);
        }
    }

    @Nested
    @DisplayName("building on one")
    final class Building {

        @Test
        @DisplayName("lets a stranger build, and only while it runs")
        void endsByItself() {
            plots.given(Plot.claimedBy(id, owner, NOON));
            sessions.open(owner, id, Duration.ofMinutes(30));
            sessions.join(guest, id);

            assertThat(sessions.admits(guest, id)).isTrue();

            now = NOON.plus(Duration.ofMinutes(31));

            // Nothing ran. The clock passed, and that is the whole of it: a rule that needed a timer would
            // have a window where the rights outlive the session.
            assertThat(sessions.admits(guest, id)).isFalse();
            assertThat(sessions.running(id)).isEmpty();
        }

        @Test
        @DisplayName("never writes the guest onto the plot, which is the entire point of the feature")
        void neverTouchesThePlot() {
            plots.given(Plot.claimedBy(id, owner, NOON));
            sessions.open(owner, id, Duration.ofMinutes(30));
            sessions.join(guest, id);

            assertThat(plots.writes).isZero();
            assertThat(plots.find(id).orElseThrow().isMember(guest)).isFalse();
            assertThat(plots.find(id).orElseThrow().members()).isEmpty();
        }

        @Test
        @DisplayName("refuses somebody who can already build, because joining would say their trust ends in an hour")
        void refusesSomebodyWhoAlreadyBuilds() {
            plots.given(Plot.claimedBy(id, owner, NOON).withMember(friend, Set.of(TrustGrade.BUILD)));
            sessions.open(owner, id, Duration.ofMinutes(30));

            assertThat(sessions.join(owner, id)).isInstanceOf(BuildSessions.Outcome.AlreadyBuilds.class);
            assertThat(sessions.join(friend, id)).isInstanceOf(BuildSessions.Outcome.AlreadyBuilds.class);
        }

        @Test
        @DisplayName("is refused when the session already holds as many as the operator allows")
        void refusesOnePastTheLimit() {
            rules = new BuildSessions.Rules(Duration.ofHours(2), 1);
            plots.given(Plot.claimedBy(id, owner, NOON));
            sessions.open(owner, id, Duration.ofMinutes(30));
            sessions.join(guest, id);

            assertThat(sessions.join(other, id)).isEqualTo(new BuildSessions.Outcome.Full(1));
            assertThat(sessions.admits(other, id)).isFalse();
        }

        @Test
        @DisplayName("ends when the plot is no longer the opener's")
        void endsWithTheOwnership() {
            // An owner opens their plot for two hours and sells it ten minutes later. The session was theirs
            // to give, and on somebody else's plot it is a stranger building on a build nobody opened.
            plots.given(Plot.claimedBy(id, owner, NOON));
            sessions.open(owner, id, Duration.ofHours(2));
            sessions.join(guest, id);

            plots.given(Plot.claimedBy(id, other, NOON.plus(Duration.ofMinutes(10))));

            assertThat(sessions.admits(guest, id))
                    .describedAs("the new owner opened nothing")
                    .isFalse();
            assertThat(sessions.running(id)).isEmpty();
        }

        @Test
        @DisplayName("lets somebody stop, and they cannot build afterwards")
        void letsThemStop() {
            plots.given(Plot.claimedBy(id, owner, NOON));
            sessions.open(owner, id, Duration.ofMinutes(30));
            sessions.join(guest, id);

            sessions.leave(guest, id);

            assertThat(sessions.admits(guest, id)).isFalse();
        }

        @Test
        @DisplayName("is refused on a plot that is not open")
        void refusesAClosedPlot() {
            plots.given(Plot.claimedBy(id, owner, NOON));

            assertThat(sessions.join(guest, id)).isInstanceOf(BuildSessions.Outcome.NotOpen.class);
            assertThat(sessions.leave(guest, id)).isInstanceOf(BuildSessions.Outcome.NotOpen.class);
        }
    }

    @Nested
    @DisplayName("closing one")
    final class Closing {

        @Test
        @DisplayName("takes the rights away at once")
        void endsItEarly() {
            plots.given(Plot.claimedBy(id, owner, NOON));
            sessions.open(owner, id, Duration.ofHours(1));
            sessions.join(guest, id);

            assertThat(sessions.close(owner, id)).isInstanceOf(BuildSessions.Outcome.Closed.class);
            assertThat(sessions.admits(guest, id)).isFalse();
            assertThat(plots.writes).isZero();
        }

        @Test
        @DisplayName("is the owner's alone")
        void isTheOwners() {
            plots.given(Plot.claimedBy(id, owner, NOON));
            sessions.open(owner, id, Duration.ofHours(1));

            assertThat(sessions.close(guest, id)).isInstanceOf(BuildSessions.Outcome.NotYours.class);
            assertThat(sessions.running(id)).isPresent();
        }
    }

    @Nested
    @DisplayName("the sweep")
    final class Sweep {

        @Test
        @DisplayName("hands back the sessions that ended, so the people building are told")
        void handsBackWhatEnded() {
            plots.given(Plot.claimedBy(id, owner, NOON));
            sessions.open(owner, id, Duration.ofMinutes(30));
            sessions.join(guest, id);

            assertThat(sessions.sweep()).isEmpty();

            now = NOON.plus(Duration.ofMinutes(31));

            assertThat(sessions.sweep())
                    .singleElement()
                    .satisfies(over -> assertThat(over.guests()).containsExactly(guest));
            assertThat(sessions.count()).isZero();
        }

        @Test
        @DisplayName("still hands back a session a build check read as over first")
        void aBuildCheckDoesNotSwallowTheEnd() {
            // A guest building when the time runs out asks whether they may, and that read used to drop the
            // session from the map. The sweep then found nothing, so the people building were never told the
            // session had ended: the one sentence the sweep exists to say went unsaid exactly when somebody
            // was there to read it.
            plots.given(Plot.claimedBy(id, owner, NOON));
            sessions.open(owner, id, Duration.ofMinutes(30));
            sessions.join(guest, id);

            now = NOON.plus(Duration.ofMinutes(31));
            assertThat(sessions.admits(guest, id)).isFalse();

            assertThat(sessions.sweep())
                    .describedAs("the guest is told, whoever read the clock first")
                    .singleElement()
                    .satisfies(over -> assertThat(over.guests()).containsExactly(guest));
        }
    }

    @Nested
    @DisplayName("listing them")
    final class Listing {

        @Test
        @DisplayName("offers every running session, the one with the most time left first")
        void longestFirst() {
            PlotId second = PlotId.of("creative", 3, 4);
            plots.given(Plot.claimedBy(id, owner, NOON));
            plots.given(Plot.claimedBy(second, other, NOON));
            sessions.open(owner, id, Duration.ofMinutes(20));
            sessions.open(other, second, Duration.ofMinutes(90));

            assertThat(sessions.allOpen())
                    .extracting(com.uxplima.plots.domain.BuildSession::plot)
                    .containsExactly(second, id);
        }

        @Test
        @DisplayName("never offers one that has run out, whether or not the sweep has been round")
        void noneThatEnded() {
            plots.given(Plot.claimedBy(id, owner, NOON));
            sessions.open(owner, id, Duration.ofMinutes(20));

            now = NOON.plus(Duration.ofMinutes(21));

            assertThat(sessions.allOpen())
                    .describedAs("a player who walks to a session that ended is a player told no at the door")
                    .isEmpty();
        }
    }
}
