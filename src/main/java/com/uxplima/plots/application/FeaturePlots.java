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

@NullMarked
public final class FeaturePlots {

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

        public int slotsIn(Showcase row) {
            return row == Showcase.PINNED ? pinnedSlots : sponsoredSlots;
        }

        public java.util.Optional<Money> forSale() {
            return sponsoredSlots > 0 ? java.util.Optional.ofNullable(price) : java.util.Optional.empty();
        }
    }

    @NullMarked
    public sealed interface Outcome {

        record Showing(Instant until) implements Outcome {}

        record RowIsFull(int slots) implements Outcome {}

        record AlreadyThere(Instant until) implements Outcome {}

        record RowIsOff() implements Outcome {}
    }

    private final FeaturedRepository featured;

    private final java.util.function.UnaryOperator<PlotId> buildOf;

    private final PlotCards cards;
    private final Supplier<Rules> rules;
    private final Clock clock;

    public FeaturePlots(FeaturedRepository featured, PlotCards cards, Supplier<Rules> rules, Clock clock) {
        this(featured, cards, rules, clock, java.util.function.UnaryOperator.identity());
    }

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
            GalleryCard card = byId.get(one.plot());
            if (card != null && drawn.size() < rules.get().slotsIn(which)) {
                drawn.add(card);
            }
        }
        return List.copyOf(drawn);
    }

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

    public void take(PlotId plot, Showcase which) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(which, "which");
        featured.take(buildOf.apply(plot), which);
    }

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

    public record Taken(int pinned, int pinnedSlots, int sponsored, int sponsoredSlots) {}

    public Taken taken() {
        Rules how = rules.get();
        return new Taken(
                how.pinnedSlots() - freeIn(Showcase.PINNED),
                how.pinnedSlots(),
                how.sponsoredSlots() - freeIn(Showcase.SPONSORED),
                how.sponsoredSlots());
    }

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
