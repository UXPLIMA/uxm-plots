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

@NullMarked
public final class Leaderboards {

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

        public int pointsFor(int place) {
            return place >= 1 && place <= honourPoints.size() ? honourPoints.get(place - 1) : 0;
        }
    }

    private final PlotCards cards;
    private final PlotLevels levels;
    private final Supplier<Rules> rules;

    private final PlotHonours honours;

    private volatile Map<BoardKind, List<BoardRow>> boards = emptyBoards();

    public Leaderboards(PlotCards cards, PlotLevels levels, Supplier<Rules> rules, PlotHonours honours) {
        this.cards = Objects.requireNonNull(cards, "cards");
        this.levels = Objects.requireNonNull(levels, "levels");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.honours = Objects.requireNonNull(honours, "honours");
    }

    public List<BoardRow> top(BoardKind kind) {
        Objects.requireNonNull(kind, "kind");
        return boards.getOrDefault(kind, List.of());
    }

    public java.util.Optional<BoardRow> at(BoardKind kind, int place) {
        List<BoardRow> board = top(kind);
        return place >= 1 && place <= board.size()
                ? java.util.Optional.of(board.get(place - 1))
                : java.util.Optional.empty();
    }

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
                BoardKind.TIPS, board(all, current, card -> tipped(card, current.tipsCurrency()), Leaderboards::money));
        built.put(
                BoardKind.LEVEL,
                board(
                        all,
                        current,
                        card -> (double) levels.of(card.id()).level(),
                        value -> String.valueOf(Math.round(value))));
        built.put(
                BoardKind.HONOURS,
                board(
                        all,
                        current,
                        card -> (double) honours.of(card.id()).points(),
                        value -> String.valueOf(Math.round(value))));

        boards = Map.copyOf(built);
    }

    private List<BoardRow> board(
            List<GalleryCard> all,
            Rules current,
            java.util.function.ToDoubleFunction<GalleryCard> score,
            java.util.function.DoubleFunction<String> written) {
        record Scored(GalleryCard card, double value) {}

        List<Scored> scored = new ArrayList<>();
        for (GalleryCard card : all) {
            if (!card.listing().listed()) {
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

    private static String nameOf(GalleryCard card) {
        return card.displayName().map(PlotName::value).orElseGet(card::ownerName);
    }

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

    private static String money(double value) {
        return value == Math.rint(value) && Math.abs(value) < 1.0e15
                ? String.valueOf((long) value)
                : String.format(Locale.ROOT, "%.2f", value);
    }
}
