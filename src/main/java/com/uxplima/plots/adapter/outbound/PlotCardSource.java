package com.uxplima.plots.adapter.outbound;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import com.uxplima.plots.application.port.PlotCards;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.VisitRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.gallery.GalleryCard;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotCardSource implements PlotCards {

    private final PlotRepository plots;
    private final PlotScores scores;
    private final VisitRepository visits;
    private final com.uxplima.plots.application.port.TipRepository tips;
    private final Function<UUID, String> names;

    public PlotCardSource(
            PlotRepository plots,
            PlotScores scores,
            VisitRepository visits,
            com.uxplima.plots.application.port.TipRepository tips,
            Function<UUID, String> names) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.scores = Objects.requireNonNull(scores, "scores");
        this.visits = Objects.requireNonNull(visits, "visits");
        this.tips = Objects.requireNonNull(tips, "tips");
        this.names = Objects.requireNonNull(names, "names");
    }

    public Optional<GalleryCard> of(PlotId id) {
        Objects.requireNonNull(id, "id");
        return plots.find(id).map(this::cardOf);
    }

    @Override
    public List<GalleryCard> all() {
        List<Plot> claimed = plots.all();
        List<GalleryCard> cards = new ArrayList<>(claimed.size());
        for (Plot plot : claimed) {
            cards.add(cardOf(plot));
        }
        return List.copyOf(cards);
    }

    private GalleryCard cardOf(Plot plot) {
        java.util.Map<com.uxplima.plots.domain.CurrencyId, com.uxplima.plots.domain.Money> tipped =
                new java.util.LinkedHashMap<>();
        for (com.uxplima.plots.domain.Money amount : tips.of(plot.id())) {
            tipped.put(amount.currency(), amount);
        }
        return new GalleryCard(
                plot.id(),
                plot.owner(),
                names.apply(plot.owner()),
                plot.displayName().orElse(null),
                plot.listing(),
                plot.claimedAt(),
                scores.of(plot.id()),
                visits.visitorsOf(plot.id()),
                tipped);
    }
}
