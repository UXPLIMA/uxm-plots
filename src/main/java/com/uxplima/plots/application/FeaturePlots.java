package com.uxplima.plots.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import com.uxplima.plots.application.port.FeaturedRepository;
import com.uxplima.plots.application.port.PlotCards;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.gallery.Featured;
import com.uxplima.plots.domain.gallery.GalleryCard;
import com.uxplima.plots.domain.gallery.Showcase;
import org.jspecify.annotations.NullMarked;

/**
 * The gallery's two rows: what the staff pinned, and what a player paid to show.
 *
 * <p><b>Neither row touches the ranking and nothing here can reach it.</b> {@link BrowsePlots} does not
 * know this class exists and is not given anything it produces. A gallery that sells rank is a gallery
 * nobody trusts, and once a visitor suspects the top of the list was bought, every build in it is worth
 * less. That separation is the whole feature; the rows themselves are the easy part.
 *
 * <p><b>The pinned row keeps its order and the sponsored row has none.</b> Staff curated the first one, so
 * it reads the way they curated it. The second is shuffled on every draw, so everybody who paid the same
 * price gets the same share of the eyes and nobody can buy the top of it: there is no top.
 *
 * <p><b>A row that has run out is not showing, and nothing sweeps.</b> Whether a build is on the wall is
 * the clock's answer on every draw. The row stays in the store, because an operator asking who paid for
 * what last month is asking a question a sweep would have deleted the answer to.
 */
@NullMarked
public final class FeaturePlots {

    /**
     * How many builds each row holds, how long a sponsorship lasts, and what it costs.
     *
     * @param pinnedSlots how many builds the staff row holds, where zero turns the row off
     * @param sponsoredSlots how many the paid row holds, where zero turns it off and stops the selling
     * @param sponsoredFor how long one sponsorship lasts
     * @param price what one costs, or nothing when the operator has not set one
     */
    @NullMarked
    public record Rules(
            int pinnedSlots,
            int sponsoredSlots,
            Duration sponsoredFor,
            @org.jspecify.annotations.Nullable Money price) {

        public Rules {
            Objects.requireNonNull(sponsoredFor, "sponsoredFor");
            pinnedSlots = Math.max(0, pinnedSlots);
            sponsoredSlots = Math.max(0, sponsoredSlots);
        }

        /** How many a row holds. */
        public int slotsIn(Showcase row) {
            return row == Showcase.PINNED ? pinnedSlots : sponsoredSlots;
        }

        /**
         * Whether a place in the paid row can be bought at all.
         *
         * <p>A row with places and no price is a row nobody can buy into, which is the right answer for
         * an operator who has turned the row on and not decided what it is worth yet.
         */
        public java.util.Optional<Money> forSale() {
            return sponsoredSlots > 0 ? java.util.Optional.ofNullable(price) : java.util.Optional.empty();
        }
    }

    /** What came of asking for a place in a row. */
    @NullMarked
    public sealed interface Outcome {

        /** It is on the wall, until the moment named. */
        record Showing(Instant until) implements Outcome {}

        /** Every place in that row is taken. */
        record RowIsFull(int slots) implements Outcome {}

        /** This build already has a place in that row. */
        record AlreadyThere(Instant until) implements Outcome {}

        /** The operator turned this row off. */
        record RowIsOff() implements Outcome {}
    }

    private final FeaturedRepository featured;

    /** The build a square belongs to, which a row keeps a place under. */
    private final java.util.function.UnaryOperator<PlotId> buildOf;

    private final PlotCards cards;
    private final Supplier<Rules> rules;
    private final Clock clock;

    public FeaturePlots(FeaturedRepository featured, PlotCards cards, Supplier<Rules> rules, Clock clock) {
        this(featured, cards, rules, clock, java.util.function.UnaryOperator.identity());
    }

    /**
     * The same, putting a merged build in a row under its root.
     *
     * <p>A card is a build, drawn under its root. A place bought from any other square of a merge was kept
     * under that square, so the money was taken, the buyer was told it was showing, and no card ever matched
     * it; and the same build could be paid for again from the root.
     */
    public FeaturePlots(
            FeaturedRepository featured,
            PlotCards cards,
            Supplier<Rules> rules,
            Clock clock,
            java.util.function.UnaryOperator<PlotId> buildOf) {
        this.buildOf = Objects.requireNonNull(buildOf, "buildOf");
        this.featured = Objects.requireNonNull(featured, "featured");
        this.cards = Objects.requireNonNull(cards, "cards");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * What one row is showing right now, as cards the gallery can draw.
     *
     * <p>The pinned row in the order it was built. The sponsored row shuffled, with the dice handed in so
     * the shuffle can be proved: a method that reached for a random number itself would be a method whose
     * fairness nobody could ever check.
     */
    public List<GalleryCard> row(Showcase which, DoubleSupplier dice) {
        Objects.requireNonNull(which, "which");
        Objects.requireNonNull(dice, "dice");
        Instant now = clock.instant();
        List<Featured> showing = new ArrayList<>();
        for (Featured one : featured.all()) {
            if (one.row() == which && one.showingAt(now)) {
                showing.add(one);
            }
        }
        showing.sort(Comparator.comparing(Featured::from));
        if (which == Showcase.SPONSORED) {
            shuffle(showing, dice);
        }
        Map<PlotId, GalleryCard> byId = new HashMap<>();
        for (GalleryCard card : cards.all()) {
            byId.put(card.id(), card);
        }
        List<GalleryCard> drawn = new ArrayList<>();
        for (Featured one : showing) {
            // A build whose plot was given back is not drawn. It is left in the store rather than deleted,
            // because the row is also the record of who paid for what.
            GalleryCard card = byId.get(one.plot());
            if (card != null && drawn.size() < rules.get().slotsIn(which)) {
                drawn.add(card);
            }
        }
        return List.copyOf(drawn);
    }

    /** Put a build in a row. */
    public Outcome put(PlotId square, Showcase which, UUID by) {
        Objects.requireNonNull(square, "square");
        PlotId plot = buildOf.apply(square);
        Objects.requireNonNull(which, "which");
        Objects.requireNonNull(by, "by");
        Rules how = rules.get();
        if (how.slotsIn(which) == 0) {
            return new Outcome.RowIsOff();
        }
        Instant now = clock.instant();
        int taken = 0;
        for (Featured one : featured.all()) {
            if (one.row() != which || !one.showingAt(now)) {
                continue;
            }
            if (one.plot().equals(plot)) {
                return new Outcome.AlreadyThere(one.until());
            }
            taken++;
        }
        if (taken >= how.slotsIn(which)) {
            return new Outcome.RowIsFull(how.slotsIn(which));
        }
        Instant until = which == Showcase.SPONSORED ? now.plus(how.sponsoredFor()) : Featured.FOREVER;
        featured.put(new Featured(plot, which, by, now, until));
        return new Outcome.Showing(until);
    }

    /**
     * Until when a build is in a row now, or nothing when it is not in it.
     *
     * <p>Asked before money moves. {@link #put} answers the same question, but only once the caller has been
     * paid, and handing the money back is a second payment that can fail.
     */
    public java.util.Optional<Instant> showingUntil(PlotId square, Showcase which) {
        Objects.requireNonNull(square, "square");
        Objects.requireNonNull(which, "which");
        PlotId plot = buildOf.apply(square);
        Instant now = clock.instant();
        for (Featured one : featured.all()) {
            if (one.row() == which && one.showingAt(now) && one.plot().equals(plot)) {
                return java.util.Optional.of(one.until());
            }
        }
        return java.util.Optional.empty();
    }

    /** Take a build out of a row. */
    public void take(PlotId plot, Showcase which) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(which, "which");
        featured.take(buildOf.apply(plot), which);
    }

    /** How many places a row has left, which is what a price and a refusal are worked out from. */
    public int freeIn(Showcase which) {
        Objects.requireNonNull(which, "which");
        Instant now = clock.instant();
        int taken = 0;
        for (Featured one : featured.all()) {
            if (one.row() == which && one.showingAt(now)) {
                taken++;
            }
        }
        return Math.max(0, rules.get().slotsIn(which) - taken);
    }

    /** What the doctor says about the two rows. */
    public String said() {
        Rules how = rules.get();
        return "pinned " + (how.pinnedSlots() - freeIn(Showcase.PINNED)) + " of " + how.pinnedSlots()
                + ", sponsored " + (how.sponsoredSlots() - freeIn(Showcase.SPONSORED)) + " of "
                + how.sponsoredSlots();
    }

    /**
     * Fisher and Yates, walked backwards with the dice handed in.
     *
     * <p>Shuffled rather than ordered because every order is a ranking to whoever is last in it, and this
     * row must not be a ranking. A build that paid the same as the one beside it gets the same share of
     * the eyes over a day, and the only way to be first is to be lucky on this draw.
     */
    private static void shuffle(List<Featured> row, DoubleSupplier dice) {
        for (int index = row.size() - 1; index > 0; index--) {
            int swap = (int) (dice.getAsDouble() * (index + 1));
            int with = Math.min(Math.max(swap, 0), index);
            Featured held = row.get(index);
            row.set(index, row.get(with));
            row.set(with, held);
        }
    }
}
