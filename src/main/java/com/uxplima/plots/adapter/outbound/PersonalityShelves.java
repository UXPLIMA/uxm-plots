package com.uxplima.plots.adapter.outbound;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.application.port.Shelves;
import com.uxplima.plots.domain.personality.Kind;
import com.uxplima.plots.domain.shop.Offer;
import org.jspecify.annotations.NullMarked;

/**
 * The four personality lists, as rows a shop can draw.
 *
 * <p>A view and never a copy. The catalogue is reloaded when an operator edits their file, and a shelf that
 * had taken a snapshot of it would be a shop selling what used to be on offer.
 *
 * <p>The price and the node come straight off the entry, because a disc's price has always lived beside the
 * sound it names. What is left behind is the entry's {@code value}, which is the only thing about a disc
 * that a shop has no business knowing.
 */
@NullMarked
public final class PersonalityShelves implements Shelves {

    private final PersonalityCatalogue catalogue;

    public PersonalityShelves(PersonalityCatalogue catalogue) {
        this.catalogue = Objects.requireNonNull(catalogue, "catalogue");
    }

    @Override
    public List<String> kinds() {
        List<String> found = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            found.add(kind.id());
        }
        return List.copyOf(found);
    }

    @Override
    public List<Offer> of(String kind) {
        Objects.requireNonNull(kind, "kind");
        Optional<Kind> ours = Kind.parse(kind);
        if (ours.isEmpty()) {
            return List.of();
        }
        List<Offer> found = new ArrayList<>();
        for (PersonalityCatalogue.Entry entry : catalogue.of(ours.get())) {
            found.add(offerOf(ours.get(), entry));
        }
        return List.copyOf(found);
    }

    @Override
    public Optional<Offer> find(String kind, String id) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        return Kind.parse(kind).flatMap(ours -> catalogue.find(ours, id).map(entry -> offerOf(ours, entry)));
    }

    private static Offer offerOf(Kind kind, PersonalityCatalogue.Entry entry) {
        return new Offer(kind.id(), entry.id(), entry.word(), entry.icon(), entry.permission(), entry.price());
    }
}
