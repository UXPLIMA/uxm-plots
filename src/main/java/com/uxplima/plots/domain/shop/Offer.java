package com.uxplima.plots.domain.shop;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.Money;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * One thing a shop offers, whatever kind of thing it is.
 *
 * <p>The shop sold discs and ambiences and nothing else, because it was written against the four
 * personality lists and knew their enum by name. Requirement seventy one asks it to sell seven kinds of
 * thing: discs, ambiences, borders, floors, walls, hologram themes and tag badges. Four of those already
 * had a gate that reads the unlock store and **no way for an unlock to ever exist**, which is the same dead
 * path this plugin keeps growing: a question asked of an answer nothing can produce.
 *
 * <p>So the shop stopped knowing what it sells. A kind is a word, an offer is a row, and the unlock store
 * has always spoken in exactly those two: {@code kind} and {@code entry}. Adding an eighth kind is a block
 * in a file.
 *
 * @param kind the namespace an unlock is written under, which is what keeps a floor called {@code brick}
 *     apart from a wall of the same name
 * @param id what is stored and what is typed
 * @param word what a player reads
 * @param icon the block a menu draws it with
 * @param permission the node that grants it, empty when the operator asks nothing
 * @param price what it costs, or nothing when it is not for sale
 */
@NullMarked
public record Offer(
        String kind,
        String id,
        String word,
        String icon,
        String permission,
        @Nullable Money price) {

    public Offer {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(word, "word");
        Objects.requireNonNull(icon, "icon");
        Objects.requireNonNull(permission, "permission");
        if (kind.isBlank() || id.isBlank()) {
            throw new IllegalArgumentException("an offer has to say what it is");
        }
    }

    /** What it costs, when it is for sale at all. */
    public Optional<Money> costs() {
        return Optional.ofNullable(price);
    }

    /**
     * Whether the operator asked nothing for it.
     *
     * <p>A node and a price are two ways of coming by a thing rather than two halves of one gate: an
     * operator may grant a floor to a rank and sell it to everybody else.
     */
    public boolean freeToAll() {
        return permission.isBlank() && price == null;
    }
}
