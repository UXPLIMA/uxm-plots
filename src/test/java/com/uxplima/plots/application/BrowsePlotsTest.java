package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotListing;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.PlotScore;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.VisitPolicy;
import com.uxplima.plots.domain.gallery.GalleryCard;
import com.uxplima.plots.domain.gallery.GalleryQuery;
import com.uxplima.plots.domain.gallery.GallerySort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Reading the gallery, and the draw behind the random button.
 *
 * <p>Requirement forty one: the button sends a player to a plot they have not seen, weighted towards the
 * ones that need eyes. Both halves are proved here.
 *
 * <p>The weighting is worth proving because a uniform pick sends the thousandth visitor to the plot that
 * already has a thousand, which is the opposite of what the button is for, and a weighting nobody checks
 * is a weighting that quietly becomes uniform the day somebody simplifies it. The dice come in from
 * outside, so every case below is an exact number rather than a run of a thousand draws and a hope.
 *
 * <p><b>"Not seen" is the half that was wrong.</b> It was answered by asking the visit store whether this
 * player had been there, and the visit counter never writes down the owner or the crew, on purpose: a
 * visit is somebody coming to see a build, and counting the people who made it would turn the number into
 * a measure of how busy they were. So the store says no for exactly the plots a player knows best, and the
 * button that sends them somewhere new sent them home.
 */
final class BrowsePlotsTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");
    private static final int CONFIDENCE = 5;
    private static final double PRIOR = 3.0d;

    private final List<GalleryCard> cards = new ArrayList<>();
    private final BrowsePlots browse = new BrowsePlots(() -> List.copyOf(cards));

    @Nested
    @DisplayName("reading it")
    final class Reading {

        @Test
        @DisplayName("hands back what matches, in the order that was asked for")
        void filtersAndSorts() {
            GalleryCard quiet = given("creative", 1, "Ayse", 2);
            GalleryCard busy = given("creative", 2, "Bora", 90);
            given("builders", 3, "Cem", 1000);

            List<GalleryCard> found = browse.run(
                    GalleryQuery.EVERYTHING.inWorld("creative").sortedBy(GallerySort.VISITS), CONFIDENCE, PRIOR);

            assertThat(found).containsExactly(busy, quiet);
        }

        @Test
        @DisplayName("hands back nothing rather than throwing when nothing matches")
        void answersAnEmptyGallery() {
            assertThat(browse.run(GalleryQuery.EVERYTHING, CONFIDENCE, PRIOR)).isEmpty();
        }
    }

    @Nested
    @DisplayName("the draw")
    final class Draw {

        @Test
        @DisplayName("weighs a plot nobody has found ten times as heavily as one nine people have")
        void weighsTowardsTheUnseen() {
            GalleryCard unseen = given("creative", 1, "Ayse", 0);
            GalleryCard found = given("creative", 2, "Bora", 9);

            // Weights are 1 and 1/10, so the pool is 1.1 wide and the first card holds the first 1/1.1 of
            // it. A throw anywhere below that lands on the plot nobody has seen.
            assertThat(draw(0.9d)).contains(unseen);
            assertThat(draw(0.99d)).contains(found);
        }

        @Test
        @DisplayName("never picks a plot the caller said to skip")
        void leavesOutWhatWasSkipped() {
            GalleryCard seen = given("creative", 1, "Ayse", 0);
            GalleryCard fresh = given("creative", 2, "Bora", 0);

            for (double throwing : new double[] {0.0d, 0.25d, 0.5d, 0.75d, 0.999d}) {
                assertThat(browse.random(
                                GalleryQuery.EVERYTHING,
                                plot -> plot.equals(seen.id()),
                                () -> throwing,
                                CONFIDENCE,
                                PRIOR))
                        .contains(fresh);
            }
        }

        @Test
        @DisplayName("hands back nothing when every plot was skipped, rather than picking one anyway")
        void answersAnEmptyPool() {
            given("creative", 1, "Ayse", 0);

            assertThat(browse.random(GalleryQuery.EVERYTHING, plot -> true, () -> 0.5d, CONFIDENCE, PRIOR))
                    .isEmpty();
        }

        @Test
        @DisplayName("still picks somebody when the dice land on the very end of the pool")
        void survivesTheEdgeOfThePool() {
            GalleryCard only = given("creative", 1, "Ayse", 0);

            assertThat(draw(0.0d)).contains(only);
            assertThat(draw(Math.nextDown(1.0d))).contains(only);
        }

        @Test
        @DisplayName("obeys the query, so a tour of one world never sends anybody to another")
        void drawsOnlyFromTheQuery() {
            GalleryCard here = given("creative", 1, "Ayse", 0);
            given("builders", 2, "Bora", 0);

            Optional<GalleryCard> picked = browse.random(
                    GalleryQuery.EVERYTHING.inWorld("creative"), plot -> false, () -> 0.99d, CONFIDENCE, PRIOR);

            assertThat(picked).contains(here);
        }
    }

    @Nested
    @DisplayName("what is worth sending somebody to")
    final class WorthSending {

        private final UUID player = UUID.randomUUID();

        @Test
        @DisplayName("a build they have already been to is not")
        void abuildTheyHaveSeen() {
            Plot theirs = Plot.claimedBy(PlotId.of("creative", 1, 1), UUID.randomUUID(), NOW);

            assertThat(BrowsePlots.notWorthSending(Optional.of(theirs), player, true))
                    .describedAs("which is the whole of what the button is for")
                    .isTrue();
        }

        @Test
        @DisplayName("their own build is not, whatever the visit store says about it")
        void theirOwnBuild() {
            Plot mine = Plot.claimedBy(PlotId.of("creative", 1, 1), player, NOW);

            // The visit store says no, because the counter never writes down an owner's own presence. A
            // rule that trusted it sends a player with ten plots to one of their own.
            assertThat(BrowsePlots.notWorthSending(Optional.of(mine), player, false))
                    .isTrue();
        }

        @Test
        @DisplayName("nor is one they are trusted on, for the same reason")
        void abuildTheyWorkOn() {
            Plot theirs = Plot.claimedBy(PlotId.of("creative", 1, 1), UUID.randomUUID(), NOW)
                    .withMember(player, java.util.Set.of(TrustGrade.BUILD));

            assertThat(BrowsePlots.notWorthSending(Optional.of(theirs), player, false))
                    .describedAs(
                            "the crew are not counted as visitors either, so the store is silent" + " about them too")
                    .isTrue();
        }

        @Test
        @DisplayName("a build whose gate would turn them away is not, because they would arrive at a refusal")
        void abuildThatWouldRefuseThem() {
            Plot shut = Plot.claimedBy(PlotId.of("creative", 1, 1), UUID.randomUUID(), NOW)
                    .withListing(PlotListing.DEFAULT.withPolicy(VisitPolicy.CLOSED));

            assertThat(BrowsePlots.notWorthSending(Optional.of(shut), player, false))
                    .isTrue();
        }

        @Test
        @DisplayName("nothing to stand on is not either")
        void unclaimedGround() {
            assertThat(BrowsePlots.notWorthSending(Optional.empty(), player, false))
                    .describedAs("dropping somebody on bare ground reads as the button being broken")
                    .isTrue();
        }

        @Test
        @DisplayName("somebody else's open build they have never seen is exactly what it is for")
        void astrangersBuild() {
            Plot theirs = Plot.claimedBy(PlotId.of("creative", 1, 1), UUID.randomUUID(), NOW);

            assertThat(BrowsePlots.notWorthSending(Optional.of(theirs), player, false))
                    .isFalse();
        }
    }

    private Optional<GalleryCard> draw(double throwing) {
        return browse.random(GalleryQuery.EVERYTHING, plot -> false, () -> throwing, CONFIDENCE, PRIOR);
    }

    private GalleryCard given(String world, int x, String ownerName, int visitors) {
        GalleryCard card = new GalleryCard(
                PlotId.of(world, x, 0),
                UUID.randomUUID(),
                ownerName,
                PlotName.of(ownerName + "'s plot", 32),
                PlotListing.DEFAULT,
                NOW,
                PlotScore.NONE,
                visitors,
                java.util.Map.of());
        cards.add(card);
        return card;
    }
}
