package com.uxplima.plots.adapter.outbound;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

import com.uxplima.plots.application.port.PlotCards;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.VisitRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.gallery.GalleryCard;
import org.jspecify.annotations.NullMarked;

/**
 * Builds the gallery's cards out of the three stores that know about a plot.
 *
 * <p>Built on the way in rather than kept. A card holds a trending score, which changes every second
 * whether anybody votes or not, and a visit count, which changes whenever somebody walks in. A cache of
 * these would be a cache with no invalidation anybody could name, and the three stores it reads are all
 * in memory, so building the lot is a walk and two map reads per plot.
 *
 * <p>The owner's name comes from whatever the server already knows. A lookup that went out to Mojang
 * would be one network call per plot per search, so the names are read from the cache and a player the
 * server has never seen is carried as an empty name rather than waited for.
 */
@NullMarked
public final class PlotCardSource implements PlotCards {

    private final PlotRepository plots;
    private final PlotScores scores;
    private final VisitRepository visits;
    private final Function<UUID, String> names;

    public PlotCardSource(
            PlotRepository plots, PlotScores scores, VisitRepository visits, Function<UUID, String> names) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.scores = Objects.requireNonNull(scores, "scores");
        this.visits = Objects.requireNonNull(visits, "visits");
        this.names = Objects.requireNonNull(names, "names");
    }

    @Override
    public List<GalleryCard> all() {
        List<Plot> claimed = plots.all();
        List<GalleryCard> cards = new ArrayList<>(claimed.size());
        for (Plot plot : claimed) {
            cards.add(new GalleryCard(
                    plot.id(),
                    plot.owner(),
                    names.apply(plot.owner()),
                    plot.displayName().orElse(null),
                    plot.listing(),
                    plot.claimedAt(),
                    scores.of(plot.id()),
                    visits.visitorsOf(plot.id())));
        }
        return List.copyOf(cards);
    }
}
