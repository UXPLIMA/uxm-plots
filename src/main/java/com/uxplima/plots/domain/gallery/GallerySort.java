package com.uxplima.plots.domain.gallery;

import java.util.Comparator;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public enum GallerySort {
    TRENDING,

    RATING,

    VISITS,

    NEWEST,

    OLDEST,

    TIPS;

    public static final GallerySort DEFAULT = TRENDING;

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

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Comparator<GalleryCard> best(int confidenceVotes, double prior) {
        return best(confidenceVotes, prior, null);
    }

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
