package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Three numbers, each answering a different question: how good people think it is, how much that is
 * worth, and how much anybody has thought about it lately.
 */
final class PlotScoreTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");
    private static final PlotId PLOT = PlotId.of("creative", 0, 0);
    private static final Duration WEEK = Duration.ofDays(7L);

    @Test
    @DisplayName("the average is what people said, and the count is what it is worth")
    void theAverageAndTheCount() {
        PlotScore score = PlotScore.of(List.of(rating(5, NOW), rating(3, NOW)), List.of(), NOW, WEEK, 0.5d);

        assertThat(score.votes()).isEqualTo(2);
        assertThat(score.average()).isEqualTo(4.0d);
        assertThat(score.rated()).isTrue();
    }

    @Test
    @DisplayName("a plot nobody has rated has no average rather than a bad one")
    void nothingIsNotZeroStars() {
        PlotScore score = PlotScore.of(List.of(), List.of(), NOW, WEEK, 0.5d);

        assertThat(score.votes()).isZero();
        assertThat(score.rated()).isFalse();
        assertThat(score.trending()).isZero();
        assertThat(PlotScore.NONE.rated()).isFalse();
    }

    @Test
    @DisplayName("one five does not beat forty fours, because the count is shown beside the average")
    void onefiveIsNotARank() {
        PlotScore lonely = PlotScore.of(List.of(rating(5, NOW)), List.of(), NOW, WEEK, 0.5d);
        PlotScore loved = PlotScore.of(manyFours(40), List.of(), NOW, WEEK, 0.5d);

        assertThat(lonely.average()).isGreaterThan(loved.average());
        assertThat(lonely.votes()).isLessThan(loved.votes());
        assertThat(lonely.trending())
                .describedAs("trending is what the front page reads, and forty people beat one")
                .isLessThan(loved.trending());
    }

    @Test
    @DisplayName("a vote halves in weight over one half life")
    void avoteHalvesWithAge() {
        PlotScore fresh = PlotScore.of(List.of(rating(4, NOW)), List.of(), NOW, WEEK, 0.5d);
        PlotScore week = PlotScore.of(List.of(rating(4, NOW.minus(WEEK))), List.of(), NOW, WEEK, 0.5d);
        PlotScore fortnight =
                PlotScore.of(List.of(rating(4, NOW.minus(WEEK.multipliedBy(2L)))), List.of(), NOW, WEEK, 0.5d);

        assertThat(week.trending()).isCloseTo(fresh.trending() / 2.0d, org.assertj.core.data.Offset.offset(0.001d));
        assertThat(fortnight.trending())
                .isCloseTo(fresh.trending() / 4.0d, org.assertj.core.data.Offset.offset(0.001d));
    }

    @Test
    @DisplayName("a visit trends too, and an old visit trends less than a new one")
    void avisitTrends() {
        // Requirement thirty eight asks for two things to decay and only one of them used to. A new build
        // has no votes; visits are the only signal it has in its first hour, and a front page built from
        // votes alone could only be reached by builds that were already being seen.
        PlotScore unseen = PlotScore.of(List.of(), List.of(), NOW, WEEK, 0.5d);
        PlotScore walkedThrough = PlotScore.of(List.of(), List.of(NOW, NOW), NOW, WEEK, 0.5d);
        PlotScore lastYear = PlotScore.of(List.of(), List.of(NOW.minus(Duration.ofDays(365L))), NOW, WEEK, 0.5d);

        assertThat(walkedThrough.trending()).isGreaterThan(unseen.trending());
        assertThat(lastYear.trending()).isLessThan(walkedThrough.trending());
        assertThat(unseen.trending()).isZero();
    }

    @Test
    @DisplayName("what a visit is worth is the operator's, and nothing is a choice they may make")
    void thevisitWeightIsTheOperators() {
        // Zero is a server whose gallery is a rating board, and it has to be reachable: a setting that
        // cannot be turned off is a setting the operator did not choose.
        PlotScore counted = PlotScore.of(List.of(), List.of(NOW), NOW, WEEK, 2.0d);
        PlotScore ignored = PlotScore.of(List.of(), List.of(NOW), NOW, WEEK, 0.0d);

        assertThat(counted.trending()).isGreaterThan(0.0d);
        assertThat(ignored.trending()).isZero();
    }

    @Test
    @DisplayName("five people yesterday beat fifty people two years ago")
    void recentBeatsOld() {
        PlotScore recent = PlotScore.of(manyFives(5, NOW.minusSeconds(86_400L)), List.of(), NOW, WEEK, 0.5d);
        PlotScore ancient = PlotScore.of(manyFives(50, NOW.minus(Duration.ofDays(730L))), List.of(), NOW, WEEK, 0.5d);

        assertThat(ancient.votes()).isGreaterThan(recent.votes());
        assertThat(recent.trending()).isGreaterThan(ancient.trending());
    }

    @Test
    @DisplayName("the average never drifts, because the total is kept rather than a running mean")
    void theaverageNeverDrifts() {
        PlotScore score =
                PlotScore.of(List.of(rating(1, NOW), rating(2, NOW), rating(2, NOW)), List.of(), NOW, WEEK, 0.5d);

        assertThat(score.total()).isEqualTo(5L);
        assertThat(score.average()).isEqualTo(5.0d / 3.0d);
    }

    @Test
    @DisplayName("a half life of nothing is refused rather than dividing by zero")
    void ahalfLifeOfNothingIsRefused() {
        assertThatThrownBy(() -> PlotScore.of(List.of(rating(5, NOW)), List.of(), NOW, Duration.ZERO, 0.5d))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a rating from the future counts as new rather than as more than new")
    void afutureRatingIsNotWorthMore() {
        PlotScore ahead = PlotScore.of(List.of(rating(5, NOW.plusSeconds(600L))), List.of(), NOW, WEEK, 0.5d);
        PlotScore now = PlotScore.of(List.of(rating(5, NOW)), List.of(), NOW, WEEK, 0.5d);

        assertThat(ahead.trending()).isEqualTo(now.trending());
    }

    @Test
    @DisplayName("an unrated plot counts as whatever the operator assumes, not as zero")
    void startsAtThePrior() {
        assertThat(PlotScore.NONE.weightedAverage(5, 3.0d)).isEqualTo(3.0d);
    }

    @Test
    @DisplayName("one five is worth less than forty fours, which the plain average gets backwards")
    void pullsASingleVoteTowardsThePrior() {
        PlotScore oneFive = PlotScore.of(List.of(rating(5, NOW)), List.of(), NOW, WEEK, 0.5d);
        PlotScore fortyFours = PlotScore.of(manyFours(40), List.of(), NOW, WEEK, 0.5d);

        assertThat(oneFive.average()).isGreaterThan(fortyFours.average());
        assertThat(oneFive.weightedAverage(5, 3.0d)).isLessThan(fortyFours.weightedAverage(5, 3.0d));
    }

    @Test
    @DisplayName("stops pulling once enough people have voted")
    void letsALargeVoteCountSpeakForItself() {
        PlotScore many = PlotScore.of(manyFours(500), List.of(), NOW, WEEK, 0.5d);

        assertThat(many.weightedAverage(5, 3.0d)).isCloseTo(many.average(), within(0.01d));
    }

    @Test
    @DisplayName("is the plain average when the operator asked for no weighting")
    void obeysAZeroConfidence() {
        PlotScore oneFive = PlotScore.of(List.of(rating(5, NOW)), List.of(), NOW, WEEK, 0.5d);

        assertThat(oneFive.weightedAverage(0, 3.0d)).isEqualTo(oneFive.average());
        assertThat(PlotScore.NONE.weightedAverage(0, 3.0d)).isZero();
    }

    @Test
    @DisplayName("refuses a confidence that is not a number of votes")
    void refusesANegativeConfidence() {
        assertThatThrownBy(() -> PlotScore.NONE.weightedAverage(-1, 3.0d)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @org.junit.jupiter.api.DisplayName("a vote in parts counts once, at the mean of what they gave")
    void avoteInPartsCountsOnce() {
        java.util.Map<String, Stars> parts = new java.util.LinkedHashMap<>();
        parts.put("build", new Stars(5));
        parts.put("detail", new Stars(4));
        parts.put("theme", new Stars(3));

        PlotScore score = PlotScore.of(
                List.of(Rating.scored(PLOT, UUID.randomUUID(), parts, NOW)),
                List.of(),
                NOW,
                java.time.Duration.ofDays(7L),
                0.5d);

        assertThat(score.votes())
                .describedAs("three parts are three rows in a table and one person in an average. Counting"
                        + " the parts is how one friend comes to count three times, and it is what every"
                        + " product in this market does the moment it adds categories")
                .isEqualTo(1);
        assertThat(score.average()).isEqualTo(4.0d);
    }

    @Test
    @org.junit.jupiter.api.DisplayName("a part nobody has scored is absent rather than a zero")
    void anunscoredPartIsAbsent() {
        java.util.Map<String, Stars> one = new java.util.LinkedHashMap<>();
        one.put("build", new Stars(5));
        one.put("detail", new Stars(5));
        java.util.Map<String, Stars> two = new java.util.LinkedHashMap<>();
        two.put("build", new Stars(3));

        PlotScore score = PlotScore.of(
                List.of(
                        Rating.scored(PLOT, UUID.randomUUID(), one, NOW),
                        Rating.scored(PLOT, UUID.randomUUID(), two, NOW)),
                List.of(),
                NOW,
                java.time.Duration.ofDays(7L),
                0.5d);

        assertThat(score.byCategory())
                .describedAs("each part is divided by the votes on that part. Dividing by the votes on the"
                        + " plot would read every unscored part as a zero, and a plot whose operator added"
                        + " a fourth category yesterday would drop a star overnight")
                .containsExactly(java.util.Map.entry("build", 4.0d), java.util.Map.entry("detail", 5.0d));
    }

    private static Rating rating(int stars, Instant when) {
        return Rating.plain(PLOT, UUID.randomUUID(), new Stars(stars), when);
    }

    private static List<Rating> manyFours(int count) {
        List<Rating> found = new java.util.ArrayList<>();
        for (int index = 0; index < count; index++) {
            found.add(rating(4, NOW));
        }
        return List.copyOf(found);
    }

    private static List<Rating> manyFives(int count, Instant when) {
        List<Rating> found = new java.util.ArrayList<>();
        for (int index = 0; index < count; index++) {
            found.add(rating(5, when));
        }
        return List.copyOf(found);
    }
}
