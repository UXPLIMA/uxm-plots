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

/**
 * Reading the gallery: what matches, in what order, and where to send somebody who has not decided.
 *
 * <p>Filtering and sorting in memory over every claimed plot, rather than in SQL. Two reasons. The cards
 * already are in memory, because the protection layer needs every plot there anyway, so a query would be
 * a round trip to fetch what is in front of us. And the trending score changes every second whether
 * anybody votes or not, so it cannot be a column to order by without a sweep that rewrites every row.
 *
 * <p>The cost is a walk over the claimed plots per search. A server with fifty thousand claimed plots
 * walks fifty thousand records and sorts what survives, on the async lane, when somebody opens a window.
 * That is a millisecond and it is bounded by what players took rather than by the size of the world.
 */
@NullMarked
public final class BrowsePlots {

    private final PlotCards cards;

    /** How the weight of an unseen plot falls away as more people find it. */
    private static final double ONE = 1.0d;

    public BrowsePlots(PlotCards cards) {
        this.cards = Objects.requireNonNull(cards, "cards");
    }

    /** Everything that matches, best first by whatever the query's order means by best. */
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

    /**
     * One plot to go and look at, weighted towards the ones nobody has found yet.
     *
     * <p>Not uniform. A uniform pick sends the tenth visitor to the plot that already has a thousand, and
     * the build nobody has seen stays unseen: that is the whole reason a random button exists. A plot's
     * weight is one over one plus its visitors, so a plot with no visitors counts for a whole entry, one
     * with one visitor for half, one with nine for a tenth. It never reaches zero, because a popular build
     * is still worth showing somebody.
     *
     * <p>What to leave out is the caller's, and it is two things rather than one: a plot the player has
     * already been to, and a plot that would refuse them at the gate. Both are left out entirely rather
     * than weighted down. Sending somebody back to a build they have seen, or to a gate that turns them
     * away, are the two outcomes that make the button look broken.
     *
     * <p>The dice come in from outside so this can be proved. A method that reached for a random number
     * itself would be a method whose weighting nobody could ever check.
     *
     * @param skip a plot to leave out of the pool entirely
     * @param dice hands back a number in [0, 1)
     */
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
        // Floating point can leave a sliver over after subtracting every weight. The last card is the
        // honest answer rather than nothing: the pool is not empty, so somebody has to be picked.
        return Optional.of(pool.get(pool.size() - 1));
    }

    /**
     * Whether sending this player to this plot would waste the draw.
     *
     * <p>Three ways it would. They have been before, which is what the button is for. The gate would turn
     * them away, so they would arrive at a refusal. <b>Or it is their own build, or one they are trusted
     * on</b>, which is the one that had been left out.
     *
     * <p>That last one cannot be answered by asking whether they have been before, and it reads as though
     * it could. The visit counter never writes down the owner or the crew, on purpose: a visit is somebody
     * coming to see a build and counting the people who made it would turn the number into a measure of
     * how busy they were. So "have you been here" is empty for exactly the plots a player knows best, and
     * the button that sends them somewhere new sent them home.
     *
     * <p>A rule rather than a line in the command, because it is a question about what the gallery is for
     * and the command only knows how to look the facts up.
     *
     * @param held the plot, or nothing when it is not claimed
     * @param beenBefore whether this player has a visit recorded on it
     */
    public static boolean notWorthSending(Optional<Plot> held, UUID player, boolean beenBefore) {
        Objects.requireNonNull(held, "held");
        Objects.requireNonNull(player, "player");
        if (beenBefore) {
            return true;
        }
        // Unclaimed is left out as well. A random button that dropped somebody on bare ground would look
        // like the thing was broken rather than like there was nothing to show them.
        return held.map(plot -> !plot.admits(player) || plot.isOwner(player) || plot.isMember(player))
                .orElse(true);
    }

    private static double weightOf(GalleryCard card) {
        return ONE / (ONE + card.visitors());
    }
}
