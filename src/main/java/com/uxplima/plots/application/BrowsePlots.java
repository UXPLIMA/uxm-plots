package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;

import com.uxplima.plots.application.port.PlotCards;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.gallery.GalleryCard;
import com.uxplima.plots.domain.gallery.GalleryQuery;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class BrowsePlots {

    private final PlotCards cards;

    private static final double ONE = 1.0d;

    public BrowsePlots(PlotCards cards) {
        this.cards = Objects.requireNonNull(cards, "cards");
    }

    public List<GalleryCard> run(GalleryQuery query, int confidenceVotes, double prior) {
        Objects.requireNonNull(query, "query");
        List<GalleryCard> found = new ArrayList<>();
        for (GalleryCard card : cards.all()) {
            if (query.accepts(card)) {
                found.add(card);
            }
        }
        found.sort(query.sort().best(confidenceVotes, prior));
        return List.copyOf(found);
    }

    public Optional<GalleryCard> random(
            GalleryQuery query, Predicate<PlotId> skip, DoubleSupplier dice, int confidenceVotes, double prior) {
        Objects.requireNonNull(skip, "skip");
        Objects.requireNonNull(dice, "dice");

        List<GalleryCard> pool = new ArrayList<>();
        double total = 0.0d;
        for (GalleryCard card : run(query, confidenceVotes, prior)) {
            if (!skip.test(card.id())) {
                pool.add(card);
                total += weightOf(card);
            }
        }
        if (pool.isEmpty()) {
            return Optional.empty();
        }
        double landed = dice.getAsDouble() * total;
        for (GalleryCard card : pool) {
            landed -= weightOf(card);
            if (landed <= 0.0d) {
                return Optional.of(card);
            }
        }
        return Optional.of(pool.get(pool.size() - 1));
    }

    public static boolean notWorthSending(Optional<Plot> held, UUID player, boolean beenBefore) {
        Objects.requireNonNull(held, "held");
        Objects.requireNonNull(player, "player");
        if (beenBefore) {
            return true;
        }
        return held.map(plot -> !plot.admits(player) || plot.isOwner(player) || plot.isMember(player))
                .orElse(true);
    }

    private static double weightOf(GalleryCard card) {
        return ONE / (ONE + card.visitors());
    }
}
