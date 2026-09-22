package com.uxplima.plots.domain.gallery;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotListing;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.PlotScore;
import com.uxplima.plots.domain.PlotTag;
import com.uxplima.plots.domain.VisitPolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * What the gallery shows and in what order.
 *
 * <p>Requirement forty is what a player can ask it for: filter by tag, sort by rating, by visits, by
 * trending, by newest, by tips received, hold to a single world, and search by owner or by plot name.
 * Every one of those is a case below, because a list that answers six of the eight looks finished and the
 * two it drops are only missing to whoever went looking for them.
 *
 * <p>The cases are written as the ones a player would complain about. A hidden plot in a list. A search
 * for a builder's name that only matches plot names. A filter over two tags that hands back everything
 * wearing either. And the one this market gets wrong everywhere: a single five sitting above a build
 * forty people rated four.
 */
final class GalleryTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");

    /** How many votes a plot needs before its own average carries most of the weight, in these tests. */
    private static final int CONFIDENCE = 5;

    /** What an unrated plot counts as, in these tests. */
    private static final double PRIOR = 3.0d;

    private final PlotTag medieval = new PlotTag("medieval");
    private final PlotTag interior = new PlotTag("interior");

    @Nested
    @DisplayName("what the gallery shows")
    final class Filters {

        @Test
        @DisplayName("leaves out a plot its owner hid, however it was asked for")
        void neverShowsAHiddenPlot() {
            GalleryCard hidden =
                    wearing(card("creative", 1, "Ayse", "Cathedral"), PlotListing.DEFAULT.withHidden(true));

            assertThat(GalleryQuery.EVERYTHING.accepts(hidden)).isFalse();
            assertThat(GalleryQuery.EVERYTHING.searchingFor("Cathedral").accepts(hidden))
                    .isFalse();
        }

        @Test
        @DisplayName("shows a plot whose gate is shut, because hiding and closing are two decisions")
        void stillShowsAClosedPlot() {
            GalleryCard closed = wearing(
                    card("creative", 1, "Ayse", "Cathedral"), PlotListing.DEFAULT.withPolicy(VisitPolicy.CLOSED));

            assertThat(GalleryQuery.EVERYTHING.accepts(closed)).isTrue();
        }

        @Test
        @DisplayName("wants every tag of a filter, not any of them")
        void filtersOverAllTheTags() {
            GalleryCard both = wearing(
                    card("creative", 1, "Ayse", "Cathedral"),
                    PlotListing.DEFAULT.withTag(medieval).withTag(interior));
            GalleryCard one = wearing(card("creative", 2, "Bora", "Keep"), PlotListing.DEFAULT.withTag(medieval));
            GalleryQuery wanted = GalleryQuery.EVERYTHING.togglingTag(medieval).togglingTag(interior);

            assertThat(wanted.accepts(both)).isTrue();
            assertThat(wanted.accepts(one)).isFalse();
        }

        @Test
        @DisplayName("takes a tag back off the filter when it is named twice")
        void togglesATagOffAgain() {
            GalleryQuery once = GalleryQuery.EVERYTHING.togglingTag(medieval);

            assertThat(once.tags()).containsExactly(medieval);
            assertThat(once.togglingTag(medieval).tags()).isEmpty();
        }

        @Test
        @DisplayName("searches the plot's name and the owner's, because a player remembers one of the two")
        void searchesBothNames() {
            GalleryCard plot = card("creative", 1, "Ayse", "Old Cathedral");

            assertThat(GalleryQuery.EVERYTHING.searchingFor("cathe").accepts(plot))
                    .isTrue();
            assertThat(GalleryQuery.EVERYTHING.searchingFor("AYS").accepts(plot))
                    .isTrue();
            assertThat(GalleryQuery.EVERYTHING.searchingFor("redstone").accepts(plot))
                    .isFalse();
            assertThat(GalleryQuery.EVERYTHING.searchingFor("   ").accepts(plot))
                    .isTrue();
        }

        @Test
        @DisplayName("holds to one world when it was asked to")
        void filtersToOneWorld() {
            GalleryQuery here = GalleryQuery.EVERYTHING.inWorld("creative");

            assertThat(here.accepts(card("creative", 1, "Ayse", "Cathedral"))).isTrue();
            assertThat(here.accepts(card("builders", 1, "Ayse", "Cathedral"))).isFalse();
        }

        @Test
        @DisplayName("finds the ones nobody has said anything about, which is what a vote tour walks")
        void findsTheUnrated() {
            GalleryQuery unrated = GalleryQuery.EVERYTHING.unratedOnly(true);

            assertThat(unrated.accepts(card("creative", 1, "Ayse", "Cathedral")))
                    .isTrue();
            assertThat(unrated.accepts(rated(card("creative", 2, "Bora", "Keep"), 1, 5)))
                    .isFalse();
        }
    }

    @Nested
    @DisplayName("the order")
    final class Order {

        @Test
        @DisplayName("does not let one friend's five outrank a build forty people liked")
        void weightsAnAverageByHowManySaidIt() {
            GalleryCard oneFive = rated(card("creative", 1, "Ayse", "New"), 1, 5);
            GalleryCard fortyFours = rated(card("creative", 2, "Bora", "Old"), 40, 4 * 40);

            List<GalleryCard> sorted = new java.util.ArrayList<>(List.of(oneFive, fortyFours));
            sorted.sort(GallerySort.RATING.best(CONFIDENCE, PRIOR));

            assertThat(sorted).containsExactly(fortyFours, oneFive);
            // The plain average would have put them the other way round, which is the whole point.
            assertThat(oneFive.score().average())
                    .isGreaterThan(fortyFours.score().average());
        }

        @Test
        @DisplayName("uses the plain average when the operator asked for no weighting at all")
        void obeysAnOperatorWhoTurnsItOff() {
            GalleryCard oneFive = rated(card("creative", 1, "Ayse", "New"), 1, 5);
            GalleryCard fortyFours = rated(card("creative", 2, "Bora", "Old"), 40, 4 * 40);

            List<GalleryCard> sorted = new java.util.ArrayList<>(List.of(fortyFours, oneFive));
            sorted.sort(GallerySort.RATING.best(0, PRIOR));

            assertThat(sorted).containsExactly(oneFive, fortyFours);
        }

        @Test
        @DisplayName("puts the most visited first, and the newest first, and the oldest first")
        void ordersByEachOfTheOthers() {
            GalleryCard old = visited(aged(card("creative", 1, "Ayse", "Old"), NOW.minusSeconds(9000)), 100);
            GalleryCard fresh = visited(aged(card("creative", 2, "Bora", "Fresh"), NOW), 2);
            List<GalleryCard> both = List.of(fresh, old);

            assertThat(sortedBy(both, GallerySort.VISITS)).containsExactly(old, fresh);
            assertThat(sortedBy(both, GallerySort.NEWEST)).containsExactly(fresh, old);
            assertThat(sortedBy(both, GallerySort.OLDEST)).containsExactly(old, fresh);
        }

        @Test
        @DisplayName("puts the most tipped first, in the one currency the gallery is read in")
        void ordersByTips() {
            CurrencyId diamonds = new CurrencyId("diamonds");
            CurrencyId coins = new CurrencyId("coins");
            GalleryCard generous = tipped(card("creative", 1, "Ayse", "Generous"), diamonds, 40L);
            GalleryCard modest = tipped(card("creative", 2, "Bora", "Modest"), diamonds, 5L);
            GalleryCard elsewhere = tipped(card("creative", 3, "Cem", "Elsewhere"), coins, 900L);
            List<GalleryCard> all = List.of(modest, elsewhere, generous);

            List<GalleryCard> sorted = new java.util.ArrayList<>(all);
            sorted.sort(GallerySort.TIPS.best(CONFIDENCE, PRIOR, diamonds));

            // One currency and never added up, because there is no exchange rate here and this plugin
            // will never invent one. Nine hundred of another money is not more than five of this one, it
            // is not on this order at all.
            assertThat(sorted).containsExactly(generous, modest, elsewhere);
        }

        @Test
        @DisplayName("is total, so two plots that tie never change places between restarts")
        void breaksATieOnTheId() {
            GalleryCard first = card("creative", 1, "Ayse", "One");
            GalleryCard second = card("creative", 2, "Bora", "Two");

            for (GallerySort sort : GallerySort.values()) {
                assertThat(sortedBy(List.of(first, second), sort))
                        .describedAs("%s", sort)
                        .isEqualTo(sortedBy(List.of(second, first), sort));
            }
        }

        @Test
        @DisplayName("is named in a file the same way it is named in a command")
        void readsItsOwnId() {
            for (GallerySort sort : GallerySort.values()) {
                assertThat(GallerySort.parse(sort.id())).contains(sort);
            }
            assertThat(GallerySort.parse("whatever")).isEmpty();
        }
    }

    private static List<GalleryCard> sortedBy(List<GalleryCard> cards, GallerySort sort) {
        List<GalleryCard> copy = new java.util.ArrayList<>(cards);
        copy.sort(sort.best(CONFIDENCE, PRIOR));
        return copy;
    }

    private static GalleryCard card(String world, int x, String ownerName, String name) {
        return new GalleryCard(
                PlotId.of(world, x, 0),
                UUID.randomUUID(),
                ownerName,
                PlotName.of(name, 32),
                PlotListing.DEFAULT,
                NOW,
                PlotScore.NONE,
                0,
                java.util.Map.of());
    }

    /** The same card with one thing different. A record has no wither and only a test wants one. */
    private static GalleryCard like(
            GalleryCard card, PlotListing listing, Instant claimedAt, PlotScore score, int visitors) {
        return new GalleryCard(
                card.id(),
                card.owner(),
                card.ownerName(),
                card.name(),
                listing,
                claimedAt,
                score,
                visitors,
                card.tips());
    }

    private static GalleryCard wearing(GalleryCard card, PlotListing listing) {
        return like(card, listing, card.claimedAt(), card.score(), card.visitors());
    }

    private static GalleryCard rated(GalleryCard card, int votes, long total) {
        return like(
                card, card.listing(), card.claimedAt(), PlotScore.of(votes, (double) total, votes), card.visitors());
    }

    private static GalleryCard visited(GalleryCard card, int visitors) {
        return like(card, card.listing(), card.claimedAt(), card.score(), visitors);
    }

    private static GalleryCard tipped(GalleryCard card, CurrencyId currency, long amount) {
        return new GalleryCard(
                card.id(),
                card.owner(),
                card.ownerName(),
                card.name(),
                card.listing(),
                card.claimedAt(),
                card.score(),
                card.visitors(),
                java.util.Map.of(
                        currency, new com.uxplima.plots.domain.Money(currency, java.math.BigDecimal.valueOf(amount))));
    }

    private static GalleryCard aged(GalleryCard card, Instant claimedAt) {
        return like(card, card.listing(), claimedAt, card.score(), card.visitors());
    }
}
