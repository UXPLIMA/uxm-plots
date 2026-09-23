package com.uxplima.plots.adapter.outbound;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.uxplima.plots.application.port.Shelves;
import com.uxplima.plots.domain.shop.Offer;
import org.jspecify.annotations.NullMarked;

/**
 * Every shelf on the server, read as one.
 *
 * <p>The shop asks one thing for everything it sells. Two catalogues asked separately would be two lists
 * to keep in step, and the one that gets forgotten is whichever an operator does not use.
 *
 * <p>The order is the order the shelves were handed over, and inside a kind it is the order the operator
 * wrote. First answer wins for a kind two shelves both claim, which is the same rule the rest of this
 * plugin uses when two files disagree: the one nearer the front is the one that was meant.
 */
@NullMarked
public final class AllShelves implements Shelves {

    private final List<Shelves> shelves;

    public AllShelves(List<Shelves> shelves) {
        this.shelves = List.copyOf(Objects.requireNonNull(shelves, "shelves"));
    }

    @Override
    public List<String> kinds() {
        Set<String> found = new LinkedHashSet<>();
        for (Shelves shelf : shelves) {
            found.addAll(shelf.kinds());
        }
        return List.copyOf(found);
    }

    @Override
    public List<Offer> of(String kind) {
        Objects.requireNonNull(kind, "kind");
        return claiming(kind).map(shelf -> shelf.of(kind)).orElse(List.of());
    }

    @Override
    public Optional<Offer> find(String kind, String id) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        return claiming(kind).flatMap(shelf -> shelf.find(kind, id));
    }

    /**
     * The one shelf that answers for a kind: the first to claim it.
     *
     * <p>Both the list and the purchase ask this, and they used to ask differently. The list took every
     * shelf's offers for a kind and the purchase took the first shelf's, so a kind two shelves both held
     * showed the same thing twice at two prices, and a click on the cheaper row charged the other one.
     */
    private Optional<Shelves> claiming(String kind) {
        String wanted = kind.toLowerCase(Locale.ROOT);
        for (Shelves shelf : shelves) {
            if (shelf.kinds().contains(wanted)) {
                return Optional.of(shelf);
            }
        }
        return Optional.empty();
    }
}
