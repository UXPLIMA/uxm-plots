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
