package com.uxplima.plots.domain.gallery;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotListing;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.PlotScore;
import org.jspecify.annotations.Nullable;

public record GalleryCard(
        PlotId id,
        UUID owner,
        String ownerName,
        @Nullable PlotName name,
        PlotListing listing,
        Instant claimedAt,
        PlotScore score,
        int visitors,
        Map<CurrencyId, Money> tips) {

    public GalleryCard {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(ownerName, "ownerName");
        Objects.requireNonNull(listing, "listing");
        Objects.requireNonNull(claimedAt, "claimedAt");
        Objects.requireNonNull(score, "score");
        Objects.requireNonNull(tips, "tips");
        tips = Map.copyOf(tips);
        if (visitors < 0) {
            throw new IllegalArgumentException("a plot cannot have " + visitors + " visitors");
        }
    }

    public Money tippedIn(CurrencyId currency) {
        Objects.requireNonNull(currency, "currency");
        return tips.getOrDefault(currency, Money.zero(currency));
    }

    public Optional<PlotName> displayName() {
        return Optional.ofNullable(name);
    }

    public boolean answersTo(String search) {
        Objects.requireNonNull(search, "search");
        String wanted = search.trim().toLowerCase(Locale.ROOT);
        if (wanted.isEmpty()) {
            return true;
        }
        if (ownerName.toLowerCase(Locale.ROOT).contains(wanted)) {
            return true;
        }
        return displayName()
                .map(PlotName::value)
                .map(value -> value.toLowerCase(Locale.ROOT).contains(wanted))
                .orElse(false);
    }
}
