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

/**
 * One plot as the gallery sees it: everything a row needs, and nothing it does not.
 *
 * <p>A flattened value rather than the plot itself. The gallery sorts thousands of these on one command
 * and asks each of them four questions, and doing that against the plot, the rating store and the visit
 * store separately would be three lookups per plot per keystroke. The cards are built once and read many
 * times.
 *
 * <p>The owner's name is carried rather than looked up. The gallery is searched by owner, which means the
 * name is read once per plot per search, and a name lookup that goes anywhere near a network would stop
 * the thread the search runs on. Whoever builds these cards reads the names from whatever cache the
 * server already keeps.
 *
 * @param id which plot this is
 * @param owner who holds it
 * @param ownerName what that player is called, empty when the server has never seen them
 * @param name what the owner called the plot, or null when they have not
 * @param listing the gate, the gallery switch and the words it wears
 * @param claimedAt when it was taken, which is what newest sorts on
 * @param score what people think of it and how much anybody has thought about it lately
 * @param visitors how many different people have been there
 * @param tips what it has been tipped, per currency, never added together
 */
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

    /**
     * What this plot has been tipped in one currency, which is nothing when nobody has.
     *
     * <p>One currency at a time and never added up. There is no exchange rate here, so a board or a sort
     * over tips is read in one money and a plot tipped in another is simply not on it.
     */
    public Money tippedIn(CurrencyId currency) {
        Objects.requireNonNull(currency, "currency");
        return tips.getOrDefault(currency, Money.zero(currency));
    }

    /** What the owner called it, when they called it anything. */
    public Optional<PlotName> displayName() {
        return Optional.ofNullable(name);
    }

    /**
     * Whether this card answers to what somebody typed in the search box.
     *
     * <p>The plot's name and the owner's, both, and a part of either is enough. A player looking for a
     * build remembers one of two things: what it was called, or who made it. Asking them which of the two
     * they are typing is asking them to know something they came here to find out.
     *
     * <p>Blank matches everything, which is what an empty box means.
     */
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
