package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotListing;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.PlotScore;
import com.uxplima.plots.domain.gallery.GalleryCard;
import com.uxplima.plots.domain.gallery.GalleryQuery;
import com.uxplima.plots.domain.gallery.GallerySort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Reading the gallery, and the draw behind the random button.
 *
 * <p>The draw is the part worth proving. A uniform pick sends the thousandth visitor to the plot that
 * already has a thousand, which is the opposite of what the button is for, and a weighting nobody checks
 * is a weighting that quietly becomes uniform the day somebody simplifies it. The dice come in from
 * outside, so every case below is an exact number rather than a run of a thousand draws and a hope.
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
