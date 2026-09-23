package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.application.port.RatingRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Rating;
import com.uxplima.plots.domain.Stars;
import com.uxplima.plots.domain.TrustGrade;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Five refusals, and every one of them is a way the market's version is gamed.
 *
 * <p>Every product in this market stores a rating and none of them checks that the voter ever stood in the
 * build. A plot rated five by one friend from a spawn point outranks a plot rated four by forty players who
 * walked round it, and the front page is then a list of who has friends.
 *
 * <p><b>Requirement thirty six's wait is on changing a vote, and it was being applied to giving one.</b>
 * Requirement thirty nine lets an operator ask for a vote in parts, and a voter who scored the build was
 * then refused the detail until the wait had passed. On the shipped hour a complete vote on a three part
 * server took two hours to give. The shipped file names no parts, so nothing on a default server would
 * ever have shown it.
 */
final class RatePlotTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");
    private static final PlotId ID = PlotId.of("creative", 1, 1);
    private static final RatePlot.Rules RULES =
            new RatePlot.Rules(Duration.ofSeconds(30L), Duration.ofHours(1L), List.of());

    private final UUID owner = UUID.randomUUID();
    private final UUID member = UUID.randomUUID();
    private final UUID visitor = UUID.randomUUID();

    private final FakePlotRepository plots = new FakePlotRepository();
    private final FakeRatings ratings = new FakeRatings();
    private final MovableClock clock = new MovableClock(NOW);
    private long stood = 60L;
    private final RatePlot rate = new RatePlot(plots, ratings, (player, plot) -> stood, clock);

    private Plot given(Plot plot) {
        plots.given(plot);
        return plot;
    }

    @Test
    @DisplayName("a merged build is rated once, on its root, whichever square the voter stands on")
    void aMergeIsRatedOnce() {
        PlotId member = PlotId.of("creative", 2, 1);
        given(Plot.claimedBy(ID, owner, NOW));
        plots.merge(member, ID);

        rate.run(visitor, member, "", new Stars(5), RULES);
        RatePlot.Outcome again = rate.run(visitor, ID, "", new Stars(1), RULES);

        assertThat(ratings.find(ID, visitor)).describedAs("kept on the build").isPresent();
        assertThat(ratings.find(member, visitor))
                .describedAs("and not on the square")
                .isEmpty();
        assertThat(again)
                .describedAs("the second is a change to the same vote, inside the wait, not a second vote")
                .isInstanceOf(RatePlot.Outcome.WaitToChange.class);
    }

    @Test
    @DisplayName("a part nobody asked for is refused rather than written")
    void apartNobodyAskedForIsRefused() {
        given(Plot.claimedBy(ID, owner, NOW));
        RatePlot.Rules inParts =
                new RatePlot.Rules(Duration.ofSeconds(30L), Duration.ofHours(1L), List.of("build", "detail"));

        RatePlot.Outcome outcome = rate.run(visitor, ID, "scale", new Stars(4), inParts);

        assertThat(outcome)
                .describedAs("a part nobody asked for is a part no window draws and no average reads, so a"
                        + " vote that took it would be a vote the voter believes they gave")
                .isInstanceOf(RatePlot.Outcome.NoSuchCategory.class);
        assertThat(ratings.find(ID, visitor)).isEmpty();
    }

    @Test
    @DisplayName("a server that names no parts takes the vote as one number")
    void nopartsNamedIsOneNumber() {
        given(Plot.claimedBy(ID, owner, NOW));

        rate.run(visitor, ID, "", new Stars(4), RULES);

        // Which is every server until an operator names one, so this is the shape almost every vote in
        // this plugin has. No part is named here or anywhere else in the code: what a server rates a
        // build on is a judgement about that server.
        assertThat(ratings.find(ID, visitor)).hasValueSatisfying(vote -> {
            assertThat(vote.byCategory()).isEmpty();
            assertThat(vote.stars()).isEqualTo(new Stars(4));
            assertThat(vote.score()).isEqualTo(4.0d);
        });
    }

    @Test
    @DisplayName("naming no part on a server that asks for parts says the same number about every one")
    void nopartNamedScoresThemAll() {
        given(Plot.claimedBy(ID, owner, NOW));
        RatePlot.Rules inParts =
                new RatePlot.Rules(Duration.ofSeconds(30L), Duration.ofHours(1L), List.of("build", "detail"));

        rate.run(visitor, ID, "", new Stars(4), inParts);

        assertThat(ratings.find(ID, visitor))
                .map(com.uxplima.plots.domain.Rating::byCategory)
                .hasValueSatisfying(parts -> assertThat(parts).containsOnlyKeys("build", "detail"));
    }

    @Test
    @DisplayName("a visitor who stayed long enough may rate it")
    void avisitorMayRate() {
        given(Plot.claimedBy(ID, owner, NOW));

        RatePlot.Outcome outcome = rate.run(visitor, ID, "", new Stars(4), RULES);

        assertThat(outcome).isInstanceOf(RatePlot.Outcome.Rated.class);
        assertThat(ratings.find(ID, visitor)).map(Rating::stars).contains(new Stars(4));
    }

    @Test
    @DisplayName("the owner cannot rate their own plot")
    void theOwnerCannotRateTheirOwn() {
        given(Plot.claimedBy(ID, owner, NOW));

        assertThat(rate.run(owner, ID, "", new Stars(5), RULES)).isInstanceOf(RatePlot.Outcome.YourOwn.class);
        assertThat(ratings.saved).isZero();
    }

    @Test
    @DisplayName("somebody who builds here is not an audience")
    void amemberCannotRate() {
        given(Plot.claimedBy(ID, owner, NOW).withMember(member, Set.of(TrustGrade.BUILD)));

        assertThat(rate.run(member, ID, "", new Stars(5), RULES)).isInstanceOf(RatePlot.Outcome.YouBuildHere.class);
        assertThat(ratings.saved).isZero();
    }

    @Test
    @DisplayName("a player who has not looked at it for long enough is told how long to stay")
    void theyhaveToStay() {
        given(Plot.claimedBy(ID, owner, NOW));
        stood = 5L;

        RatePlot.Outcome outcome = rate.run(visitor, ID, "", new Stars(5), RULES);

        assertThat(outcome).isInstanceOf(RatePlot.Outcome.StayLonger.class);
        RatePlot.Outcome.StayLonger stay = (RatePlot.Outcome.StayLonger) outcome;
        assertThat(stay.needed()).isEqualTo(Duration.ofSeconds(30L));
        assertThat(stay.stood()).isEqualTo(Duration.ofSeconds(5L));
        assertThat(ratings.saved).isZero();
    }

    @Test
    @DisplayName("changing a vote too soon is refused, and says how long is left")
    void changingTooSoonIsRefused() {
        given(Plot.claimedBy(ID, owner, NOW));
        rate.run(visitor, ID, "", new Stars(5), RULES);

        clock.advance(Duration.ofMinutes(20L));
        RatePlot.Outcome outcome = rate.run(visitor, ID, "", new Stars(1), RULES);

        assertThat(outcome).isInstanceOf(RatePlot.Outcome.WaitToChange.class);
        assertThat(((RatePlot.Outcome.WaitToChange) outcome).left()).isEqualTo(Duration.ofMinutes(40L));
        assertThat(ratings.find(ID, visitor)).map(Rating::stars).contains(new Stars(5));
    }

    @Test
    @DisplayName("changing a vote after the wait replaces it rather than adding one")
    void changingLaterReplaces() {
        given(Plot.claimedBy(ID, owner, NOW));
        rate.run(visitor, ID, "", new Stars(5), RULES);

        clock.advance(Duration.ofHours(2L));
        RatePlot.Outcome outcome = rate.run(visitor, ID, "", new Stars(2), RULES);

        assertThat(outcome).isInstanceOf(RatePlot.Outcome.Rated.class);
        assertThat(((RatePlot.Outcome.Rated) outcome).changed()).isTrue();
        assertThat(ratings.of(ID)).hasSize(1);
        assertThat(ratings.find(ID, visitor)).map(Rating::stars).contains(new Stars(2));
    }

    @Test
    @DisplayName("scoring a part they have not scored is not changing their vote, so there is no wait")
    void asecondPartIsNotAChange() {
        given(Plot.claimedBy(ID, owner, NOW));
        RatePlot.Rules inParts =
                new RatePlot.Rules(Duration.ofSeconds(30L), Duration.ofHours(1L), List.of("build", "detail", "theme"));

        rate.run(visitor, ID, "build", new Stars(5), inParts);
        clock.advance(Duration.ofSeconds(20L));
        RatePlot.Outcome outcome = rate.run(visitor, ID, "detail", new Stars(3), inParts);

        // The whole of what categories are for. Refused here, the voter scores the build, is told to come
        // back in an hour for the detail, and does not.
        assertThat(outcome)
                .describedAs("a part nobody has scored is the same opinion still being given, and a wait"
                        + " on it is a wait on giving a vote rather than on changing one")
                .isInstanceOf(RatePlot.Outcome.Rated.class);
        assertThat(ratings.find(ID, visitor))
                .map(Rating::byCategory)
                .hasValueSatisfying(parts -> assertThat(parts).containsOnlyKeys("build", "detail"));
    }

    @Test
    @DisplayName("scoring a part they already scored is changing their vote, so the wait holds")
    void thesamePartAgainIsAChange() {
        given(Plot.claimedBy(ID, owner, NOW));
        RatePlot.Rules inParts =
                new RatePlot.Rules(Duration.ofSeconds(30L), Duration.ofHours(1L), List.of("build", "detail"));

        rate.run(visitor, ID, "build", new Stars(5), inParts);
        clock.advance(Duration.ofMinutes(20L));
        RatePlot.Outcome outcome = rate.run(visitor, ID, "build", new Stars(1), inParts);

        // The reason the wait exists: nobody sits on a plot moving a rating up and down.
        assertThat(outcome).isInstanceOf(RatePlot.Outcome.WaitToChange.class);
        assertThat(ratings.find(ID, visitor))
                .map(Rating::byCategory)
                .hasValueSatisfying(parts -> assertThat(parts).containsEntry("build", new Stars(5)));
    }

    @Test
    @DisplayName("a number with no part named writes every part, so the wait holds on it")
    void thewholeVoteAgainIsAChange() {
        given(Plot.claimedBy(ID, owner, NOW));
        RatePlot.Rules inParts =
                new RatePlot.Rules(Duration.ofSeconds(30L), Duration.ofHours(1L), List.of("build", "detail"));

        rate.run(visitor, ID, "build", new Stars(5), inParts);
        clock.advance(Duration.ofSeconds(20L));
        RatePlot.Outcome outcome = rate.run(visitor, ID, "", new Stars(1), inParts);

        // It overwrites the part they scored twenty seconds ago as well as the one they have not, so it is
        // a change however little of it is new.
        assertThat(outcome).isInstanceOf(RatePlot.Outcome.WaitToChange.class);
    }

    @Test
    @DisplayName("a part that is not a part is answered as that, rather than as a wait")
    void amistypedPartIsNotAWait() {
        given(Plot.claimedBy(ID, owner, NOW));
        RatePlot.Rules inParts =
                new RatePlot.Rules(Duration.ofSeconds(30L), Duration.ofHours(1L), List.of("build", "detail"));

        rate.run(visitor, ID, "build", new Stars(5), inParts);
        clock.advance(Duration.ofSeconds(20L));
        RatePlot.Outcome outcome = rate.run(visitor, ID, "buidl", new Stars(3), inParts);

        // Told to come back in an hour, they come back in an hour and mistype it again.
        assertThat(outcome).isInstanceOf(RatePlot.Outcome.NoSuchCategory.class);
    }

    @Test
    @DisplayName("a plot nobody owns has nothing to judge")
    void anUnclaimedPlotHasNothingToJudge() {
        assertThat(rate.run(visitor, ID, "", new Stars(5), RULES)).isEqualTo(new RatePlot.Outcome.NotClaimed(ID));
    }

    /** Ratings in a map, one per player per plot. */
    private static final class FakeRatings implements RatingRepository {

        private final Map<String, Rating> rows = new LinkedHashMap<>();
        private int saved;

        @Override
        public Optional<Rating> find(PlotId plot, UUID voter) {
            return Optional.ofNullable(rows.get(plot + "|" + voter));
        }

        @Override
        public List<Rating> of(PlotId plot) {
            List<Rating> found = new ArrayList<>();
            for (Rating rating : rows.values()) {
                if (rating.plot().equals(plot)) {
                    found.add(rating);
                }
            }
            return List.copyOf(found);
        }

        @Override
        public void save(Rating rating) {
            saved++;
            rows.put(rating.plot() + "|" + rating.voter(), rating);
        }

        @Override
        public void forget(PlotId plot) {
            rows.entrySet().removeIf(entry -> entry.getValue().plot().equals(plot));
        }
    }

    private static final class MovableClock extends Clock {

        private Instant now;

        MovableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration by) {
            now = now.plus(by);
        }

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
    }
}
