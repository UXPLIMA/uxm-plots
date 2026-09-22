package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import com.uxplima.plots.application.port.PlotCards;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.board.BoardKind;
import com.uxplima.plots.domain.board.BoardRow;
import com.uxplima.plots.domain.gallery.GalleryCard;
import org.jspecify.annotations.NullMarked;

/**
 * The lists a server puts on a wall, built on a timer and read from a snapshot.
 *
 * <p>This is the one cache in the plugin, and it is worth saying why it is not the thing every other part
 * refuses to do. A phase, a score and a level are never stored because a stored copy is wrong the moment
 * something changes and nothing knows to fix it. A board is different: it is a running order over every
 * plot on the server, it is read several times a second per player by a scoreboard, and it being a minute
 * out of date is not a defect. Sorting fifty thousand plots on a placeholder tick is.
 *
 * <p>So the invalidation is a timer and nothing else, which is the whole of what makes it safe: there is no
 * question anywhere of whether something remembered to refresh it.
 *
 * <p>Only plots that have something to show are on a board. A server with two rated plots has a rating
 * board of two lines rather than two lines and forty eight zeros.
 *
 * @see #rebuild() which is the only thing that changes what a board says
 */
@NullMarked
public final class Leaderboards {

    /**
     * What the operator has decided about the boards.
     *
     * @param size how many lines a board holds
     * @param tipsCurrency which money the tips board counts, because there is no exchange rate here
     * @param confidenceVotes how many votes a plot needs before its own average carries the weight
     * @param prior what a plot with nothing said about it counts as
     */
    public record Rules(
            int size,
            CurrencyId tipsCurrency,
            int confidenceVotes,
            double prior,
            java.util.List<Integer> honourPoints) {

        public Rules {
            Objects.requireNonNull(tipsCurrency, "tipsCurrency");
            honourPoints = java.util.List.copyOf(Objects.requireNonNull(honourPoints, "honourPoints"));
            if (size < 1) {
                throw new IllegalArgumentException("a board cannot hold " + size + " lines");
            }
        }

        /**
         * What a place in a contest is worth on the honours board.
         *
         * <p>The operator's list, and a place past the end of it is worth nothing. Entering is not an
         * honour: a board that gave a point for turning up would be a board of who enters most.
         */
        public int pointsFor(int place) {
            return place >= 1 && place <= honourPoints.size() ? honourPoints.get(place - 1) : 0;
        }
    }

    private final PlotCards cards;
    private final PlotLevels levels;
    private final Supplier<Rules> rules;

    /** What every contest that has closed handed out, which is where the honours board comes from. */
    private final Supplier<java.util.List<com.uxplima.plots.domain.contest.ArchivedBuild>> honours;

    /** The last snapshot built. Replaced whole, so a reader never sees half a board. */
    private volatile Map<BoardKind, List<BoardRow>> boards = emptyBoards();

    public Leaderboards(
            PlotCards cards,
            PlotLevels levels,
            Supplier<Rules> rules,
            Supplier<java.util.List<com.uxplima.plots.domain.contest.ArchivedBuild>> honours) {
        this.cards = Objects.requireNonNull(cards, "cards");
        this.levels = Objects.requireNonNull(levels, "levels");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.honours = Objects.requireNonNull(honours, "honours");
    }

    /**
     * One board as it was last built.
     *
     * <p>A map read and nothing else. This is what a placeholder calls, several times a second per player,
     * and it must stay that way: anything that sorted here would sort once per line of every scoreboard on
     * the server.
     */
    public List<BoardRow> top(BoardKind kind) {
        Objects.requireNonNull(kind, "kind");
        return boards.getOrDefault(kind, List.of());
    }

    /** One line of one board, when the board is that long. */
    public java.util.Optional<BoardRow> at(BoardKind kind, int place) {
        List<BoardRow> board = top(kind);
        return place >= 1 && place <= board.size()
                ? java.util.Optional.of(board.get(place - 1))
                : java.util.Optional.empty();
    }

    /**
     * Build every board again.
     *
     * <p>The only thing that changes what a board says, and it runs on a timer on the async lane. One walk
     * over the cards builds all five, because the expensive half is reading them and the sorting is cheap
     * beside it.
     */
    public void rebuild() {
        Rules current = rules.get();
        List<GalleryCard> all = cards.all();
        Map<BoardKind, List<BoardRow>> built = new EnumMap<>(BoardKind.class);

        built.put(
                BoardKind.RATING,
                board(
                        all,
                        current,
                        card -> card.score().rated()
                                ? card.score().weightedAverage(current.confidenceVotes(), current.prior())
                                : Double.NEGATIVE_INFINITY,
                        value -> String.format(Locale.ROOT, "%.2f", value)));
        built.put(
                BoardKind.TRENDING,
                board(
                        all,
                        current,
                        card -> card.score().trending(),
                        value -> String.format(Locale.ROOT, "%.1f", value)));
        built.put(
                BoardKind.VISITS,
                board(all, current, card -> (double) card.visitors(), value -> String.valueOf(Math.round(value))));
        built.put(
                BoardKind.TIPS,
                board(
                        all,
                        current,
                        card -> tipped(card, current.tipsCurrency()),
                        value -> String.format(Locale.ROOT, "%.2f", value)));
        built.put(
                BoardKind.LEVEL,
                board(
                        all,
                        current,
                        card -> (double) levels.of(card.id()).level(),
                        value -> String.valueOf(Math.round(value))));
        // What each plot has won, read once out of the archive rather than per plot. A walk per card
        // would be a walk over every archived build for every plot on the server.
        Map<com.uxplima.plots.domain.PlotId, Integer> won = new java.util.HashMap<>();
        for (com.uxplima.plots.domain.contest.ArchivedBuild build : honours.get()) {
            int points = current.pointsFor(build.place());
            if (points > 0) {
                won.merge(build.plot(), points, Integer::sum);
            }
        }
        built.put(
                BoardKind.HONOURS,
                board(
                        all,
                        current,
                        card -> (double) won.getOrDefault(card.id(), 0),
                        value -> String.valueOf(Math.round(value))));

        boards = Map.copyOf(built);
    }

    /** One board: score every card, drop the ones with nothing to show, and take the top few. */
    private List<BoardRow> board(
            List<GalleryCard> all,
            Rules current,
            java.util.function.ToDoubleFunction<GalleryCard> score,
            java.util.function.DoubleFunction<String> written) {
        record Scored(GalleryCard card, double value) {}

        List<Scored> scored = new ArrayList<>();
        for (GalleryCard card : all) {
            if (!card.listing().listed()) {
                // A plot its owner hid is off the wall as well as out of the gallery. A board is the most
                // public thing this plugin draws, so hiding has to mean hiding.
                continue;
            }
            double value = score.applyAsDouble(card);
            if (value > 0.0d) {
                scored.add(new Scored(card, value));
            }
        }
        scored.sort(Comparator.comparingDouble(Scored::value)
                .reversed()
                .thenComparing(one -> one.card().id().toString()));

        List<BoardRow> rows = new ArrayList<>();
        for (int index = 0; index < Math.min(scored.size(), current.size()); index++) {
            Scored one = scored.get(index);
            rows.add(new BoardRow(index + 1, one.card().id(), nameOf(one.card()), written.apply(one.value())));
        }
        return List.copyOf(rows);
    }

    /** What a line is called: the plot's own name, or its owner's when it has none. */
    private static String nameOf(GalleryCard card) {
        return card.displayName().map(PlotName::value).orElseGet(card::ownerName);
    }

    /**
     * What this plot has been tipped in the one currency the board counts.
     *
     * <p>One currency and never added up. A plot tipped only in another money is not on this board at all
     * rather than sitting at the bottom of it, which is the honest answer when there is no exchange rate.
     */
    private static double tipped(GalleryCard card, CurrencyId currency) {
        return card.tippedIn(currency).toDouble();
    }

    private static Map<BoardKind, List<BoardRow>> emptyBoards() {
        Map<BoardKind, List<BoardRow>> empty = new EnumMap<>(BoardKind.class);
        for (BoardKind kind : BoardKind.values()) {
            empty.put(kind, List.of());
        }
        return Map.copyOf(empty);
    }
}
