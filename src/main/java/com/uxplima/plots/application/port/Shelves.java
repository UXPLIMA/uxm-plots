package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.plots.domain.shop.Offer;
import org.jspecify.annotations.NullMarked;

/**
 * Everything this server has for sale, by kind.
 *
 * <p>A port because the shop must not know where an offer came from. A disc comes out of the personality
 * catalogue, which carries its own price beside the sound it names; a floor comes out of a shop file, which
 * carries a price beside a name a world file gave meaning to. The shop asks for a kind and gets rows.
 *
 * <p>The kinds are read rather than listed, so a window that draws a button per kind draws the eighth one
 * the day an operator writes it.
 */
@NullMarked
public interface Shelves {

    /** Every kind this server sells anything of, in a stable order. */
    List<String> kinds();

    /** Everything of one kind, in the order the operator wrote it. */
    List<Offer> of(String kind);

    /** One offer, or nothing when this server does not sell it. */
    Optional<Offer> find(String kind, String id);
}
