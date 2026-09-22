package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotListing;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.PlotScore;
import com.uxplima.plots.domain.board.BoardKind;
import com.uxplima.plots.domain.board.BoardRow;
import com.uxplima.plots.domain.gallery.GalleryCard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * The lists a server puts on a wall.
 *
 * <p>The case that carries the design is the first one: a board says nothing until it is built. It is the
 * only cache in this plugin, the timer is the only thing that changes it, and reading one is a map lookup
 * because a scoreboard asks several times a second per player.
 */
final class LeaderboardsTest {

    private static final Instant NOW = Instant.parse("2026-10-05T18:00:00Z");

    private final CurrencyId diamonds = new CurrencyId("diamonds");
    private final List<GalleryCard> cards = new ArrayList<>();

    private Leaderboards.Rules rules = new Leaderboards.Rules(10, diamonds, 0, 3.0d, List.of(5, 3, 2));

    private final Leaderboards boards =
            new Leaderboards(() -> List.copyOf(cards), levelsOf(), () -> rules, noHonours());

    /** No contest has ever closed, which is what every board but the honours one is tested against. */
    private static com.uxplima.plots.application.PlotHonours noHonours() {
        return new com.uxplima.plots.application.PlotHonours(List::of, List::of, plot -> java.util.Optional.empty());
    }

    @org.junit.jupiter.api.Nested
    @DisplayName("the honours board")
    final class Honours {

        @Test
        @DisplayName("counts what a plot won, by the places the operator priced")
        void countsWhatAPlotWon() {
            given("Cathedral", 0, 0, 1, "0");
            given("Bridge", 1, 0, 1, "0");
            Leaderboards honoured = new Leaderboards(
                    () -> List.copyOf(cards),
                    levelsOf(),
                    () -> rules,
                    honoursOf(List.of(won("autumn", 1, 0), won("spring", 2, 0), won("autumn", 1, 1))));

            honoured.rebuild();

            assertThat(honoured.top(com.uxplima.plots.domain.board.BoardKind.HONOURS))
                    .extracting(com.uxplima.plots.domain.board.BoardRow::value)
                    .describedAs("first is five and second is three, so a plot that won once and came"
                            + " second once scores eight and a plot that won once scores five")
                    .containsExactly("8", "5");
        }

        @Test
        @DisplayName("gives nothing for a place the operator did not price")
        void anunpricedPlaceIsWorthNothing() {
            given("Cathedral", 0, 0, 1, "0");
            Leaderboards honoured = new Leaderboards(
                    () -> List.copyOf(cards), levelsOf(), () -> rules, honoursOf(List.of(won("autumn", 9, 0))));

            honoured.rebuild();

            assertThat(honoured.top(com.uxplima.plots.domain.board.BoardKind.HONOURS))
                    .describedAs("entering is not an honour, and a board that gave a point for turning up"
                            + " would be a board of who enters most. A plot worth nothing is off the"
                            + " board rather than last on it, the same way an unrated plot is")
                    .isEmpty();
        }

        /** The honours, walked the way production walks them, so the test drives the same class. */
        private com.uxplima.plots.application.PlotHonours honoursOf(
                List<com.uxplima.plots.domain.contest.ArchivedBuild> archive) {
            com.uxplima.plots.application.PlotHonours honours = new com.uxplima.plots.application.PlotHonours(
                    () -> archive, () -> rules.honourPoints(), plot -> java.util.Optional.of(builderOf(plot.x())));
            honours.rebuild();
            return honours;
        }

        /**
         * One builder per plot, and they still hold it.
         *
         * <p>An honour is worn only while one of the people who made it holds the ground, so a plot whose
         * two wins were by two different strangers would wear neither. Here the plot is the same
         * builder's every time, which is what a board of what plots have won is about.
         */
        private java.util.UUID builderOf(int x) {
            return java.util.UUID.nameUUIDFromBytes(("builder-" + x).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        private com.uxplima.plots.domain.contest.ArchivedBuild won(String contest, int place, int x) {
            return new com.uxplima.plots.domain.contest.ArchivedBuild(
                    contest,
                    contest,
                    place,
                    com.uxplima.plots.domain.PlotId.of("creative", x, 0),
                    java.util.Set.of(builderOf(x)),
                    null,
                    1.0d,
                    java.time.Instant.EPOCH,
                    contest + "-" + place + ".snapshot");
        }
    }

    @Nested
    @DisplayName("a board")
    final class Boards {

        @Test
        @DisplayName("says nothing until it has been built, because a timer is what fills it")
        void saysNothingUntilBuilt() {
            given("Cathedral", 5, 5, 100, "0");

            // Nothing has run. Reading a board is a map lookup and never a sort, so an unbuilt board is
            // empty rather than quietly built on the spot.
            assertThat(boards.top(BoardKind.VISITS)).isEmpty();

            boards.rebuild();

            assertThat(boards.top(BoardKind.VISITS)).isNotEmpty();
        }

        @Test
        @DisplayName("puts the best first and counts from one")
        void putsTheBestFirst() {
            given("Quiet", 1, 1, 10, "0");
            given("Busy", 2, 2, 900, "0");
            boards.rebuild();

            assertThat(boards.top(BoardKind.VISITS))
                    .extracting(BoardRow::name, BoardRow::place)
                    .containsExactly(
                            org.assertj.core.groups.Tuple.tuple("Busy", 1),
                            org.assertj.core.groups.Tuple.tuple("Quiet", 2));
        }

        @Test
        @DisplayName("holds only as many lines as the operator asked for")
        void holdsTheOperatorsSize() {
            rules = new Leaderboards.Rules(2, diamonds, 0, 3.0d, List.of(5, 3, 2));
            for (int index = 0; index < 5; index++) {
                given("Plot " + index, index, 0, index + 1, "0");
            }
            boards.rebuild();

            assertThat(boards.top(BoardKind.VISITS)).hasSize(2);
        }

        @Test
        @DisplayName("leaves out a plot with nothing to show, rather than filling the wall with zeros")
        void leavesOutTheEmpty() {
            given("Seen", 1, 1, 5, "0");
            given("Unseen", 2, 2, 0, "0");
            boards.rebuild();

            assertThat(boards.top(BoardKind.VISITS))
                    .singleElement()
                    .satisfies(row -> assertThat(row.name()).isEqualTo("Seen"));
        }

        @Test
        @DisplayName("leaves out a plot its owner hid, because a board is the most public thing here")
        void leavesOutTheHidden() {
            given("Shown", 1, 1, 5, "0");
            GalleryCard hidden = cards.remove(cards.size() - 1);
            given("Hidden", 2, 2, 50, "0");
            cards.set(cards.size() - 1, hide(cards.get(cards.size() - 1)));
            cards.add(hidden);
            boards.rebuild();

            assertThat(boards.top(BoardKind.VISITS)).extracting(BoardRow::name).doesNotContain("Hidden");
        }

        @Test
        @DisplayName("counts tips in one currency and never adds two together")
        void countsOneCurrency() {
            given("Paid in diamonds", 1, 1, 0, "40");
            cards.add(card(
                    "Paid in coins",
                    PlotId.of("creative", 2, 2),
                    0,
                    Map.of(new CurrencyId("coins"), new Money(new CurrencyId("coins"), new BigDecimal("999")))));
            boards.rebuild();

            assertThat(boards.top(BoardKind.TIPS))
                    .singleElement()
                    .satisfies(row -> assertThat(row.name()).isEqualTo("Paid in diamonds"));
        }

        @Test
        @DisplayName("hands back nothing for a place further down than there are plots")
        void answersPastTheEnd() {
            given("Only one", 1, 1, 5, "0");
            boards.rebuild();

            assertThat(boards.at(BoardKind.VISITS, 1)).isPresent();
            assertThat(boards.at(BoardKind.VISITS, 2)).isEmpty();
            assertThat(boards.at(BoardKind.VISITS, 0)).isEmpty();
        }

        @Test
        @DisplayName("is called by the plot's own name, or its owner's when it has none")
        void namesTheLine() {
            cards.add(new GalleryCard(
                    PlotId.of("creative", 9, 9),
                    UUID.randomUUID(),
                    "Ayse",
                    null,
                    PlotListing.DEFAULT,
                    NOW,
                    PlotScore.NONE,
                    7,
                    Map.of()));
            boards.rebuild();

            assertThat(boards.top(BoardKind.VISITS))
                    .singleElement()
                    .satisfies(row -> assertThat(row.name()).isEqualTo("Ayse"));
        }
    }

    private void given(String name, int x, int z, int visitors, String tipped) {
        cards.add(card(
                name,
                PlotId.of("creative", x, z),
                visitors,
                new BigDecimal(tipped).signum() == 0
                        ? Map.of()
                        : Map.of(diamonds, new Money(diamonds, new BigDecimal(tipped)))));
    }

    private static GalleryCard card(String name, PlotId plot, int visitors, Map<CurrencyId, Money> tips) {
        return new GalleryCard(
                plot,
                UUID.randomUUID(),
                "Somebody",
                PlotName.of(name, 32),
                PlotListing.DEFAULT,
                NOW,
                PlotScore.NONE,
                visitors,
                tips);
    }

    private static GalleryCard hide(GalleryCard card) {
        return new GalleryCard(
                card.id(),
                card.owner(),
                card.ownerName(),
                card.name(),
                card.listing().withHidden(true),
                card.claimedAt(),
                card.score(),
                card.visitors(),
                card.tips());
    }

    /** A ladder that puts every plot at level one, because the level board is not what these prove. */
    private PlotLevels levelsOf() {
        return new PlotLevels(
                new com.uxplima.plots.application.FakeForgetting(),
                new com.uxplima.plots.application.FakeForgetting(),
                new com.uxplima.plots.application.FakeTipRepository(),
                new com.uxplima.plots.application.FakeContestResultRepository(),
                () -> com.uxplima.plots.domain.level.LevelCurve.DEFAULT,
                () -> com.uxplima.plots.domain.level.LevelWeights.DEFAULT);
    }
}
