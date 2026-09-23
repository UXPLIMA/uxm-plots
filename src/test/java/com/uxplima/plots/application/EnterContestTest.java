package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Stars;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSchedule;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.ContestVote;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.Judging;
import com.uxplima.plots.domain.contest.Repeat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Putting a build into a contest, and taking it out again.
 *
 * <p>Requirement forty nine names two entry modes and this is the first of them: the player enters with a
 * plot they already own. The other is handed out next door, in {@code HandOutAPlotTest}. A contest is one
 * mode or the other and each refuses the other's ground, which is the last case in the first block below.
 *
 * <p>Requirement fifty is here too, in the part of it this class decides: a team may enter, every member
 * is on the entry, and plot ownership is untouched. What a team is worth at the end is proved where that
 * happens, in {@code SettleContestTest}. How a team grows on ground the contest handed out, where the plot
 * cannot say who may build, is the invitation block below.
 *
 * <p>The case that carries the design is the one before it: whatever happens, the plot is exactly as
 * owned afterwards as it was before. A plugin that entered a contest by moving the plot would have to
 * move it back, and the code that moves it back runs once a month and loses somebody's build the first
 * time it is wrong.
 */
final class EnterContestTest {

    private static final Instant OPENS = Instant.parse("2026-10-05T18:00:00Z");

    private final UUID owner = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final PlotId plot = PlotId.of("creative", 1, 2);
    private final PlotId another = PlotId.of("creative", 3, 4);

    private final FakePlotRepository plots = new FakePlotRepository();
    private final FakeContestEntryRepository entries = new FakeContestEntryRepository();
    private final FakeContestVoteRepository votes = new FakeContestVoteRepository();

    private Instant now = OPENS.plus(Duration.ofHours(1));

    private final EnterContest entering = new EnterContest(entries, plots, votes, new Clock() {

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
    @DisplayName("entering")
    final class Entering {

        @Test
        @DisplayName("puts the build in and leaves the plot exactly as owned as it was")
        void neverTouchesOwnership() {
            plots.given(Plot.claimedBy(plot, owner, OPENS));

            assertThat(entering.enter(owner, contest(0), plot, null)).isInstanceOf(EnterContest.Outcome.Entered.class);

            assertThat(plots.writes).isZero();
            assertThat(plots.find(plot).orElseThrow().owner()).isEqualTo(owner);
            assertThat(plots.find(plot).orElseThrow().members()).isEmpty();
        }

        @Test
        @DisplayName("takes a team, and every member is on the entry")
        void takesATeam() {
            plots.given(Plot.claimedBy(plot, owner, OPENS).withMember(friend, Set.of(TrustGrade.BUILD)));

            entering.enter(owner, contest(0), plot, "The Bricklayers");
            entering.join(friend, contest(0), plot);

            ContestEntry entry = entries.entryOn(plot).orElseThrow();
            assertThat(entry.isTeam()).isTrue();
            assertThat(entry.team()).contains("The Bricklayers");
            assertThat(entry.builders()).containsExactlyInAnyOrder(owner, friend);
            assertThat(plots.writes).isZero();
        }

        @Test
        @DisplayName("refuses somebody who does not build on the plot they named")
        void refusesSomebodyElsesBuild() {
            plots.given(Plot.claimedBy(plot, owner, OPENS));

            assertThat(entering.enter(stranger, contest(0), plot, null))
                    .isInstanceOf(EnterContest.Outcome.NotTheirs.class);
        }

        @Test
        @DisplayName("refuses a second entry from the same person")
        void refusesASecondEntry() {
            plots.given(Plot.claimedBy(plot, owner, OPENS));
            plots.given(Plot.claimedBy(another, owner, OPENS));
            entering.enter(owner, contest(0), plot, null);

            assertThat(entering.enter(owner, contest(0), another, null))
                    .isInstanceOf(EnterContest.Outcome.AlreadyIn.class);
        }

        @Test
        @DisplayName("a merged build is entered once, on its root, whichever square it was entered from")
        void aMergeIsEnteredOnce() {
            PlotId member = PlotId.of("creative", 2, 2);
            plots.given(Plot.claimedBy(plot, owner, OPENS).withMember(friend, Set.of(TrustGrade.BUILD)));
            plots.merge(member, plot);

            EnterContest.Outcome entered = entering.enter(owner, contest(0), member, null);

            assertThat(entered).isInstanceOf(EnterContest.Outcome.Entered.class);
            assertThat(((EnterContest.Outcome.Entered) entered).entry().plot())
                    .describedAs("written on the build, so the freeze holds every square of it")
                    .isEqualTo(plot);
            assertThat(entering.enter(friend, contest(0), plot, null))
                    .describedAs("the same build, stood on from its other square")
                    .isInstanceOf(EnterContest.Outcome.PlotAlreadyEntered.class);
            assertThat(entering.join(friend, contest(0), member))
                    .describedAs("and joining it from any square finds the entry")
                    .isInstanceOf(EnterContest.Outcome.Joined.class);
        }

        @Test
        @DisplayName("refuses a build that is already entered by somebody else")
        void refusesADoubleEnteredBuild() {
            plots.given(Plot.claimedBy(plot, owner, OPENS).withMember(friend, Set.of(TrustGrade.BUILD)));
            entering.enter(owner, contest(0), plot, null);

            assertThat(entering.enter(friend, contest(0), plot, null))
                    .isInstanceOf(EnterContest.Outcome.PlotAlreadyEntered.class);
        }

        @Test
        @DisplayName("refuses one past the capacity the file names")
        void refusesOnePastTheCapacity() {
            plots.given(Plot.claimedBy(plot, owner, OPENS));
            plots.given(Plot.claimedBy(another, friend, OPENS));
            entering.enter(owner, contest(1), plot, null);

            assertThat(entering.enter(friend, contest(1), another, null)).isEqualTo(new EnterContest.Outcome.Full(1));
        }

        @Test
        @DisplayName("is refused in every phase but building")
        void refusesOutsideBuilding() {
            plots.given(Plot.claimedBy(plot, owner, OPENS));

            now = OPENS.minus(Duration.ofHours(1));
            assertThat(entering.enter(owner, contest(0), plot, null))
                    .isEqualTo(new EnterContest.Outcome.NotAccepting(ContestPhase.ANNOUNCED));

            now = OPENS.plus(Duration.ofHours(25));
            assertThat(entering.enter(owner, contest(0), plot, null))
                    .isEqualTo(new EnterContest.Outcome.NotAccepting(ContestPhase.LOCKED));

            now = OPENS.plus(Duration.ofHours(100));
            assertThat(entering.enter(owner, contest(0), plot, null))
                    .isEqualTo(new EnterContest.Outcome.NotAccepting(ContestPhase.CLOSED));
        }

        @Test
        @DisplayName("refuses a plot in a contest that hands out its own")
        void refusesAPlotInAFreshPlotContest() {
            plots.given(Plot.claimedBy(plot, owner, OPENS));

            assertThat(entering.enter(owner, fresh(), plot, null))
                    .isEqualTo(new EnterContest.Outcome.WrongMode(EntryMode.FRESH_PLOT));
        }

        @Test
        @DisplayName("refuses a join on ground the contest handed out to somebody nobody asked")
        void refusesAJoinOnHandedOutGround() {
            // The plot a contest hands out is nobody's, so the plot cannot say who may join the team on it.
            // Opening the gate would pay a stranger who waits for a good build and joins it, so on that
            // ground a join needs an invitation from somebody on the entry. The block below holds the rest.
            entries.save(ContestEntry.team("build-off", plot, Set.of(owner), "The Bricklayers", owner, OPENS));

            assertThat(entering.join(friend, fresh(), plot))
                    .isEqualTo(new EnterContest.Outcome.NotInvited("build-off"));
            assertThat(entries.entryOn(plot).orElseThrow().builders()).containsExactly(owner);
        }
    }

    /**
     * A team on ground the contest handed out.
     *
     * <p>This used to be impossible, and {@code docs/notes/2026-09-22-a-team-cannot-be-joined-on-a-fresh-plot.md}
     * says why: the plot is nobody's, so a join could ask nobody's consent. Somebody on the entry asks now,
     * and only the person asked may join, onto that entry and no other.
     */
    @Nested
    @DisplayName("inviting")
    final class Inviting {

        private void entered() {
            entries.save(ContestEntry.team("build-off", plot, Set.of(owner), "The Bricklayers", owner, OPENS));
        }

        @Test
        @DisplayName("lets the person asked join the team, and the invitation is spent by it")
        void theOneAskedJoins() {
            entered();

            assertThat(entering.invite(owner, fresh(), friend))
                    .isEqualTo(new EnterContest.Outcome.Invited(
                            entries.entryOn(plot).orElseThrow(), friend));
            assertThat(entering.invitedTo(friend, "build-off")).contains(plot);
            assertThat(entering.join(friend, fresh(), plot)).isInstanceOf(EnterContest.Outcome.Joined.class);

            assertThat(entries.entryOn(plot).orElseThrow().builders()).containsExactlyInAnyOrder(owner, friend);
            assertThat(entering.invitedTo(friend, "build-off")).isEmpty();
            assertThat(plots.writes).isZero();
        }

        @Test
        @DisplayName("lets nobody else in on it, and nobody in on any other entry")
        void anInvitationIsForOneEntry() {
            entered();
            entries.save(ContestEntry.team("build-off", another, Set.of(stranger), "Others", stranger, OPENS));
            entering.invite(owner, fresh(), friend);

            assertThat(entering.join(stranger, fresh(), plot)).isInstanceOf(EnterContest.Outcome.AlreadyIn.class);
            assertThat(entering.join(friend, fresh(), another))
                    .isEqualTo(new EnterContest.Outcome.NotInvited("build-off"));
            assertThat(entries.entryOn(another).orElseThrow().builders()).containsExactly(stranger);
        }

        @Test
        @DisplayName("lapses when whoever sent it has left the entry")
        void lapsesWithTheSender() {
            entries.save(
                    ContestEntry.team("build-off", plot, Set.of(owner, stranger), "The Bricklayers", owner, OPENS));
            entering.invite(stranger, fresh(), friend);
            entering.withdraw(stranger, fresh());

            assertThat(entering.join(friend, fresh(), plot))
                    .isEqualTo(new EnterContest.Outcome.NotInvited("build-off"));
        }

        @Test
        @DisplayName("is onto an entry, and does not follow whoever sent it to another team")
        void followsTheEntryNotTheSender() {
            UUID captain = UUID.randomUUID();
            entries.save(
                    ContestEntry.team("build-off", plot, Set.of(owner, stranger), "The Bricklayers", owner, OPENS));
            entries.save(ContestEntry.team("build-off", another, Set.of(captain), "Others", captain, OPENS));
            entering.invite(stranger, fresh(), friend);
            entering.withdraw(stranger, fresh());
            entering.invite(captain, fresh(), stranger);
            entering.join(stranger, fresh(), another);

            // The sender builds the other entry now, and the invitation they sent was onto the first one.
            assertThat(entering.join(friend, fresh(), another))
                    .isEqualTo(new EnterContest.Outcome.NotInvited("build-off"));
            assertThat(entries.entryOn(another).orElseThrow().builders()).containsExactlyInAnyOrder(captain, stranger);
        }

        @Test
        @DisplayName("lapses when entries close")
        void lapsesWithTheEntries() {
            entered();
            entering.invite(owner, fresh(), friend);

            now = OPENS.plus(Duration.ofHours(25));
            assertThat(entering.join(friend, fresh(), plot))
                    .isEqualTo(new EnterContest.Outcome.NotAccepting(ContestPhase.LOCKED));
            assertThat(entering.invite(owner, fresh(), stranger))
                    .isEqualTo(new EnterContest.Outcome.NotAccepting(ContestPhase.LOCKED));
        }

        @Test
        @DisplayName("is asked only by somebody on an entry, of somebody who is not on one")
        void askedByTheInOfTheOut() {
            entered();

            assertThat(entering.invite(friend, fresh(), stranger))
                    .isEqualTo(new EnterContest.Outcome.NotIn("build-off"));
            assertThat(entering.invite(owner, fresh(), owner)).isEqualTo(new EnterContest.Outcome.TheyAreIn(owner));
        }

        @Test
        @DisplayName("is refused on an own plot contest, where the plot's trust already answers")
        void refusedOnOwnPlots() {
            plots.given(Plot.claimedBy(plot, owner, OPENS));
            entering.enter(owner, contest(0), plot, "The Bricklayers");

            assertThat(entering.invite(owner, contest(0), friend))
                    .isEqualTo(new EnterContest.Outcome.WrongMode(EntryMode.OWN_PLOT));
            assertThat(entering.join(friend, contest(0), plot)).isInstanceOf(EnterContest.Outcome.NotTheirs.class);
        }
    }

    @Nested
    @DisplayName("withdrawing")
    final class Withdrawing {

        @Test
        @DisplayName("takes the whole entry away when the last person leaves")
        void takesTheEntryWithTheLastOne() {
            plots.given(Plot.claimedBy(plot, owner, OPENS));
            entering.enter(owner, contest(0), plot, null);

            assertThat(entering.withdraw(owner, contest(0)))
                    .asInstanceOf(
                            org.assertj.core.api.InstanceOfAssertFactories.type(EnterContest.Outcome.Withdrawn.class))
                    .satisfies(gone -> assertThat(gone.entryRemoved()).isTrue());
            assertThat(entries.entryOn(plot)).isEmpty();
        }

        @Test
        @DisplayName("takes the scores with it, or the same build entered again inherits them")
        void takesTheScoresWithIt() {
            // Votes are keyed to the contest and the build, not to the entry row. Left behind, the same
            // builder entering the same plot an hour later starts on somebody else's score, and the
            // voters cannot put it right: the store still says they have judged that build, so the tour
            // never offers it to them again.
            plots.given(Plot.claimedBy(plot, owner, OPENS));
            entering.enter(owner, contest(0), plot, null);
            votes.save(new ContestVote(
                    "build-off", plot, stranger, Map.of(ContestVote.OVERALL, new Stars(5)), OPENS, false));

            entering.withdraw(owner, contest(0));

            assertThat(votes.on("build-off", plot)).isEmpty();
        }

        @Test
        @DisplayName("keeps a team's scores, because the build is still entered")
        void keepsTheTeamsScores() {
            plots.given(Plot.claimedBy(plot, owner, OPENS).withMember(friend, Set.of(TrustGrade.BUILD)));
            entering.enter(owner, contest(0), plot, "The Bricklayers");
            entering.join(friend, contest(0), plot);
            votes.save(new ContestVote(
                    "build-off", plot, stranger, Map.of(ContestVote.OVERALL, new Stars(4)), OPENS, false));

            entering.withdraw(friend, contest(0));

            assertThat(votes.on("build-off", plot)).hasSize(1);
        }

        @Test
        @DisplayName("leaves a team's entry standing when one of them goes")
        void leavesTheTeamStanding() {
            plots.given(Plot.claimedBy(plot, owner, OPENS).withMember(friend, Set.of(TrustGrade.BUILD)));
            entering.enter(owner, contest(0), plot, "The Bricklayers");
            entering.join(friend, contest(0), plot);

            entering.withdraw(friend, contest(0));

            assertThat(entries.entryOn(plot).orElseThrow().builders()).containsExactly(owner);
        }

        @Test
        @DisplayName("is refused once building is over, because a build is being voted on")
        void refusesAfterBuilding() {
            plots.given(Plot.claimedBy(plot, owner, OPENS));
            entering.enter(owner, contest(0), plot, null);

            now = OPENS.plus(Duration.ofHours(40));

            assertThat(entering.withdraw(owner, contest(0))).isInstanceOf(EnterContest.Outcome.NotAccepting.class);
            assertThat(entries.entryOn(plot)).isPresent();
        }

        @Test
        @DisplayName("says so when they are not in it")
        void refusesSomebodyWhoIsNotIn() {
            assertThat(entering.withdraw(owner, contest(0))).isEqualTo(new EnterContest.Outcome.NotIn("build-off"));
        }
    }

    private static ContestSpec contest(int capacity) {
        return spec(EntryMode.OWN_PLOT, capacity);
    }

    private static ContestSpec fresh() {
        return spec(EntryMode.FRESH_PLOT, 0);
    }

    /** The pool a fresh-plot contest hands out, which the spec now refuses to be without. */
    private static final com.uxplima.plots.domain.contest.FreshPlots POOL =
            new com.uxplima.plots.domain.contest.FreshPlots(
                    "creative",
                    new com.uxplima.plots.domain.PlotCoordinates(0, 0),
                    new com.uxplima.plots.domain.PlotCoordinates(3, 3),
                    com.uxplima.plots.domain.contest.Afterwards.RETURN_TO_THE_POOL);

    private static ContestSpec spec(EntryMode mode, int capacity) {
        return new ContestSpec(
                "build-off",
                "The Build Off",
                "A lighthouse",
                "",
                false,
                false,
                mode,
                mode == EntryMode.FRESH_PLOT ? POOL : null,
                null,
                capacity,
                new ContestSchedule(
                        OPENS, Duration.ofHours(24), Duration.ofHours(12), Duration.ofHours(48), Repeat.ONCE),
                new Judging(1.0d, 0.0d, Duration.ofSeconds(60), "", Set.of(), java.util.List.of()));
    }
}
