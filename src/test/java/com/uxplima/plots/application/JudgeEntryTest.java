package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Stars;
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
 * Judging an entry, and the five defences that make a result mean something.
 *
 * <p>The first one is the one every competitor leaves open, so it is tested first and it is checked first
 * in the code: nobody judges an entry they built. A contest without it is won by whoever entered with three
 * accounts, and no amount of dwell time or cooldown makes up for it.
 *
 * <p><b>The sixth is requirement fifty four read from the voter's side.</b> Judging is public, jury, or a
 * weighted mix, so a contest that gives the public no share of it is a contest the public cannot vote in,
 * and a contest with no jury share has nobody judging it however many people hold the node. Both were
 * taken and then silently left out of the reckoning, which is the worst shape a refusal can take: the
 * voter is told it counted and only a standing compared against what they thought they had said would
 * ever show it.
 */
final class JudgeEntryTest {

    private static final Instant OPENS = Instant.parse("2026-10-05T18:00:00Z");

    /** Twenty five hours in: building is over, the gap has passed, judging is open. */
    private static final Instant JUDGING = OPENS.plus(Duration.ofHours(26));

    private final UUID builder = UUID.randomUUID();
    private final UUID mate = UUID.randomUUID();
    private final UUID visitor = UUID.randomUUID();
    private final UUID judge = UUID.randomUUID();
    private final PlotId plot = PlotId.of("creative", 1, 2);
    private final PlotId other = PlotId.of("creative", 3, 4);

    private final FakeContestEntryRepository entries = new FakeContestEntryRepository();
    private final FakeContestVoteRepository votes = new FakeContestVoteRepository();
    private final FakePlotRepository plots = new FakePlotRepository();
    private final Map<UUID, Duration> stood = new HashMap<>();

    private Instant now = JUDGING;

    private final JudgeEntry judging = new JudgeEntry(
            entries,
            votes,
            (player, where) -> stood.getOrDefault(player, Duration.ofHours(1)),
            (player, contest) -> player.equals(judge),
            new Clock() {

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
            },
            plots);

    @Nested
    @DisplayName("the defences")
    final class Defences {

        @Test
        @DisplayName("never let somebody judge a build they are behind, however many accounts they have")
        void refuseTheBuilder() {
            entries.save(
                    ContestEntry.team("build-off", plot, Set.of(builder, mate), "The Bricklayers", builder, OPENS));

            assertThat(judging.judge(builder, contest(), plot, five())).isInstanceOf(JudgeEntry.Outcome.TheirOwn.class);
            assertThat(judging.judge(mate, contest(), plot, five())).isInstanceOf(JudgeEntry.Outcome.TheirOwn.class);
            assertThat(votes.on("build-off", plot)).isEmpty();
        }

        @Test
        @DisplayName("refuse the plot's owner and everybody trusted on it, as the everyday rating does")
        void refuseWhoeverBuildsThere() {
            // Requirement sixty: the same defences as the everyday rating, which refuses the owner and every
            // trusted member. A member entered the owner's plot alone, and the owner and a friend on the trust
            // list were both free to score it.
            UUID owner = UUID.randomUUID();
            plots.given(com.uxplima.plots.domain.Plot.claimedBy(plot, owner, OPENS)
                    .withMember(visitor, Set.of(com.uxplima.plots.domain.TrustGrade.INTERACT)));
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));

            assertThat(judging.judge(owner, contest(), plot, five())).isInstanceOf(JudgeEntry.Outcome.TheirOwn.class);
            assertThat(judging.judge(visitor, contest(), plot, five())).isInstanceOf(JudgeEntry.Outcome.TheirOwn.class);
            assertThat(votes.on("build-off", plot)).isEmpty();
            assertThat(judging.nextToJudge(owner, contest()))
                    .describedAs("and the tour does not send them there either")
                    .isEmpty();
        }

        @Test
        @DisplayName("refuse a vote outside the judging phase, at both ends")
        void refuseOutsideJudging() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));

            now = OPENS.plus(Duration.ofHours(1));
            assertThat(judging.judge(visitor, contest(), plot, five()))
                    .isEqualTo(new JudgeEntry.Outcome.NotJudging(ContestPhase.BUILDING));

            now = OPENS.plus(Duration.ofDays(30));
            assertThat(judging.judge(visitor, contest(), plot, five()))
                    .isEqualTo(new JudgeEntry.Outcome.NotJudging(ContestPhase.CLOSED));
        }

        @Test
        @DisplayName("refuse somebody who has not looked at the build for long enough")
        void refuseAGlance() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));
            stood.put(visitor, Duration.ofSeconds(10));

            assertThat(judging.judge(visitor, contest(), plot, five()))
                    .isEqualTo(new JudgeEntry.Outcome.LookLonger(Duration.ofSeconds(60), Duration.ofSeconds(10)));
        }

        @Test
        @DisplayName("refuse a vote on a build that is not entered")
        void refuseSomethingNotEntered() {
            assertThat(judging.judge(visitor, contest(), plot, five()))
                    .isInstanceOf(JudgeEntry.Outcome.NoSuchEntry.class);
        }

        @Test
        @DisplayName("refuse a member of the public who tries to score by category")
        void refuseCategoriesFromThePublic() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));

            // A contest the public does vote in, or the answer would be that their vote counts for
            // nothing at all rather than that categories are the jury's.
            assertThat(judging.judge(visitor, mixedWithCategories(), plot, Map.of("build", new Stars(5))))
                    .isInstanceOf(JudgeEntry.Outcome.NotAJudge.class);
        }

        @Test
        @DisplayName("refuse the public outright on a contest a jury decides on its own")
        void refuseThePublicOnAJuryContest() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));

            // Requirement fifty four: judging is public, jury, or a weighted mix. A contest that gives
            // the public no share of it is a contest the public cannot vote in, and the vote used to be
            // taken: stored, answered with a score, paid for by the vote reward, and then left out of the
            // reckoning because the share it would be weighed by is nothing.
            assertThat(judging.judge(visitor, withCategories(), plot, Map.of(ContestVote.OVERALL, new Stars(5))))
                    .isInstanceOf(JudgeEntry.Outcome.OnlyAJuryVotes.class);
            assertThat(votes.on("build-off", plot))
                    .describedAs("and nothing is written, or the standing would carry a vote the reckoning"
                            + " never looks at")
                    .isEmpty();
        }

        @Test
        @DisplayName("a judge on a contest with no jury votes as a player, and it counts")
        void ajudgeWithoutAJuryIsAPlayer() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));

            // The node says who may judge. A contest that asked for no jury asked nobody to judge it, so
            // filing their vote as a jury vote would drop it into the same hole from the other side: a
            // staff member's vote stored and then weighed by a share of nothing.
            assertThat(judging.judge(judge, contest(), plot, Map.of(ContestVote.OVERALL, new Stars(4))))
                    .isInstanceOf(JudgeEntry.Outcome.Judged.class);
            assertThat(votes.on("build-off", plot))
                    .singleElement()
                    .satisfies(vote -> assertThat(vote.jury()).isFalse());
            assertThat(judging.standing(contest())
                            .get(0)
                            .score()
                            .rankedBy(contest().judging()))
                    .describedAs("counted, which is the whole of the difference")
                    .isEqualTo(4.0d);
        }

        @Test
        @DisplayName("refuse a judge who scores some of the categories and not all of them")
        void refuseHalfAJuryCard() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));

            assertThat(judging.judge(judge, withCategories(), plot, Map.of("build", new Stars(5))))
                    .isInstanceOf(JudgeEntry.Outcome.WrongCategories.class);
            assertThat(judging.judge(
                            judge,
                            withCategories(),
                            plot,
                            Map.of("build", new Stars(5), "detail", new Stars(4), "vibes", new Stars(5))))
                    .isInstanceOf(JudgeEntry.Outcome.WrongCategories.class);
        }
    }

    @Nested
    @DisplayName("a vote that counts")
    final class Counting {

        @Test
        @DisplayName("is one per person, and a second one replaces the first")
        void replacesTheFirst() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));

            judging.judge(visitor, contest(), plot, five());
            JudgeEntry.Outcome again =
                    judging.judge(visitor, contest(), plot, Map.of(ContestVote.OVERALL, new Stars(1)));

            assertThat(again)
                    .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.type(JudgeEntry.Outcome.Judged.class))
                    .satisfies(judged -> {
                        assertThat(judged.changed()).isTrue();
                        assertThat(judged.score().publicVotes()).isEqualTo(1);
                        assertThat(judged.score().publicAverage()).isEqualTo(1.0d);
                    });
        }

        @Test
        @DisplayName("counts a judge apart from the public, and mixes them by the contest's own weights")
        void keepsTheTwoSidesApart() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));
            ContestSpec mixed = mixed();

            judging.judge(visitor, mixed, plot, Map.of(ContestVote.OVERALL, new Stars(2)));
            judging.judge(judge, mixed, plot, Map.of(ContestVote.OVERALL, new Stars(4)));

            // Half each: two and four make three.
            assertThat(judging.scoreOf(mixed, plot).rankedBy(mixed.judging())).isEqualTo(3.0d);
        }

        @Test
        @DisplayName("gives a side nobody voted on no say, rather than counting it as nothing")
        void dropsASideNobodyVotedOn() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));
            ContestSpec mixed = mixed();

            judging.judge(visitor, mixed, plot, Map.of(ContestVote.OVERALL, new Stars(4)));

            // Not two. A contest whose jury has not finished would otherwise show every entry at half.
            assertThat(judging.scoreOf(mixed, plot).rankedBy(mixed.judging())).isEqualTo(4.0d);
        }

        @Test
        @DisplayName("averages a jury card rather than adding it up, so a category does not make a judge louder")
        void averagesAJuryCard() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));
            ContestSpec categories = withCategories();

            judging.judge(
                    judge,
                    categories,
                    plot,
                    Map.of("build", new Stars(5), "detail", new Stars(4), "theme", new Stars(3)));

            assertThat(judging.scoreOf(categories, plot).juryAverage()).isEqualTo(4.0d);
        }
    }

    @Nested
    @DisplayName("the tour")
    final class Tour {

        @Test
        @DisplayName("never offers somebody their own entry")
        void neverOffersTheirOwn() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));

            assertThat(judging.nextToJudge(builder, contest())).isEmpty();
        }

        @Test
        @DisplayName("moves on once an entry has been judged, and stops when they are all done")
        void movesOn() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));
            entries.save(ContestEntry.alone("build-off", other, mate, OPENS.plusSeconds(60)));

            assertThat(judging.nextToJudge(visitor, contest()))
                    .get()
                    .satisfies(next -> assertThat(next.plot()).isEqualTo(plot));

            judging.judge(visitor, contest(), plot, five());

            assertThat(judging.nextToJudge(visitor, contest()))
                    .get()
                    .satisfies(next -> assertThat(next.plot()).isEqualTo(other));

            judging.judge(visitor, contest(), other, five());

            assertThat(judging.nextToJudge(visitor, contest())).isEmpty();
        }
    }

    @Nested
    @DisplayName("how it stands")
    final class Standing {

        @Test
        @DisplayName("puts the best first and breaks a tie on who entered first")
        void ordersTheEntries() {
            entries.save(ContestEntry.alone("build-off", plot, builder, OPENS));
            entries.save(ContestEntry.alone("build-off", other, mate, OPENS.plusSeconds(60)));

            judging.judge(visitor, contest(), plot, Map.of(ContestVote.OVERALL, new Stars(3)));
            judging.judge(visitor, contest(), other, Map.of(ContestVote.OVERALL, new Stars(5)));

            assertThat(judging.standing(contest()).get(0).entry().plot()).isEqualTo(other);

            // A second member of the public, not the judge: this contest weighs the jury at nothing, so a
            // jury vote here would count for nothing and the two would not tie at all.
            UUID second = UUID.randomUUID();
            judging.judge(second, contest(), plot, Map.of(ContestVote.OVERALL, new Stars(5)));
            judging.judge(second, contest(), other, Map.of(ContestVote.OVERALL, new Stars(3)));

            // Both average four now, so the one entered first comes first.
            assertThat(judging.standing(contest()).get(0).entry().plot()).isEqualTo(plot);
        }
    }

    private static Map<String, Stars> five() {
        return Map.of(ContestVote.OVERALL, new Stars(5));
    }

    private static ContestSpec contest() {
        return spec(new Judging(1.0d, 0.0d, Duration.ofSeconds(60), "", Set.of(), List.of()));
    }

    private static ContestSpec mixed() {
        return spec(new Judging(0.5d, 0.5d, Duration.ofSeconds(60), "judge.node", Set.of(), List.of()));
    }

    /** Categories on a contest the public still has half of, so the public may vote and may not score parts. */
    private static ContestSpec mixedWithCategories() {
        return spec(new Judging(
                0.5d, 0.5d, Duration.ofSeconds(60), "judge.node", Set.of(), List.of("build", "detail", "theme")));
    }

    private static ContestSpec withCategories() {
        return spec(new Judging(
                0.0d, 1.0d, Duration.ofSeconds(60), "judge.node", Set.of(), List.of("build", "detail", "theme")));
    }

    private static ContestSpec spec(Judging judging) {
        return new ContestSpec(
                "build-off",
                "The Build Off",
                "A lighthouse",
                "",
                false,
                false,
                EntryMode.OWN_PLOT,
                null,
                null,
                0,
                new ContestSchedule(
                        OPENS, Duration.ofHours(24), Duration.ofHours(1), Duration.ofHours(48), Repeat.ONCE),
                judging);
    }
}
