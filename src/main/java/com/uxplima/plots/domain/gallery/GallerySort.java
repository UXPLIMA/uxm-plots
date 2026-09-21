package com.uxplima.plots.domain.gallery;

import java.util.Comparator;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * The orders a gallery can be read in.
 *
 * <p>Every one of them ends in the plot's own id. That is not a tidiness rule: two plots with the same
 * rating, the same visits or the same claim second would otherwise come back in whatever order the list
 * happened to hold, which is a different order after a restart and a page two that repeats a row from
 * page one. A total order costs one string comparison and removes a whole class of complaint.
 */
public enum GallerySort {

    /** What anybody has thought about lately, which is the only order a build made this week can reach. */
    TRENDING,

    /** What people think of it, weighted by how many of them said so. */
    RATING,

    /** How many different people have been there. */
    VISITS,

    /** The most recently claimed first, which is where a build in progress lives. */
    NEWEST,

    /** The longest held first, which is where the landmarks are. */
    OLDEST,

    /**
     * What people have paid for, in the currency the gallery is read in.
     *
     * <p>One currency and never added up, because there is no exchange rate here. A plot tipped only in
     * another money is not on this order at all rather than being ranked at nothing.
     */
    TIPS;

    /** What the gallery opens on. */
    public static final GallerySort DEFAULT = TRENDING;

    /** Read what a menu file or a command wrote, or nothing when it names no order. */
    public static Optional<GallerySort> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (GallerySort sort : values()) {
            if (sort.name().equals(wanted)) {
                return Optional.of(sort);
            }
        }
        return Optional.empty();
    }

    /** The id a file and a command write, which is the name lowered. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Best first, by whatever this order means by best.
     *
     * @param confidenceVotes how many votes it takes before a plot's own average carries most of the weight
     * @param prior what a plot with nothing said about it counts as
     */
    public Comparator<GalleryCard> best(int confidenceVotes, double prior) {
        return best(confidenceVotes, prior, null);
    }

    /**
     * The same, in a named currency for the order that needs one.
     *
     * @param tipsIn which money the tips order counts, which every other order ignores
     */
    public Comparator<GalleryCard> best(
            int confidenceVotes,
            double prior,
            com.uxplima.plots.domain.@org.jspecify.annotations.Nullable CurrencyId tipsIn) {
        Comparator<GalleryCard> by =
                switch (this) {
                    case TRENDING ->
                        Comparator.comparingDouble(
                                        (GalleryCard card) -> card.score().trending())
                                .reversed();
                    case RATING ->
                        Comparator.comparingDouble(
                                        (GalleryCard card) -> card.score().weightedAverage(confidenceVotes, prior))
                                .reversed();
                    case VISITS ->
                        Comparator.comparingInt(GalleryCard::visitors).reversed();
                    case NEWEST -> Comparator.comparing(GalleryCard::claimedAt).reversed();
                    case OLDEST -> Comparator.comparing(GalleryCard::claimedAt);
                    case TIPS ->
                        Comparator.comparing((GalleryCard card) -> tipsIn == null
                                        ? java.math.BigDecimal.ZERO
                                        : card.tippedIn(tipsIn).amount())
                                .reversed();
                };
        return by.thenComparing(card -> card.id().toString());
    }
}
