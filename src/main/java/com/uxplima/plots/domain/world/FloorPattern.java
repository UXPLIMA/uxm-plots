package com.uxplima.plots.domain.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

/**
 * One floor an owner may put on their plot, out of the world's own catalogue.
 *
 * <p><b>A pattern is a list and never a block.</b> The two things anybody actually asks for are a
 * chequerboard and a mix, and neither is expressible with one material. Every product in this market that
 * offers a single block ends up with operators writing schematics to get a floor with two colours in it.
 *
 * <p><b>The weight is how many of the repeating slots a material takes,</b> which is what {@link #sequence}
 * hands back. Three of stone against one of gold is four slots, and the plan walks those slots by position,
 * so the same plot repainted twice looks the same both times and a mix comes out as a weave rather than as
 * noise. A weight is not a dice roll: a floor that was different every time it was applied would be a floor
 * nobody could match across two plots.
 *
 * <p><b>A permission or a purchase may gate one.</b> The name here is the node an operator hands out; the
 * purchase side is the unlock store, under {@link #KIND}, which is the same store the discs use and which
 * grants for good rather than per plot. A blank name is a floor everybody has, which is what a world's
 * plain floors should be.
 *
 * @param id what a player types and what an unlock is written under
 * @param parts the materials and their weights, in the order they repeat
 * @param tile how many blocks wide one square of the pattern is, at least one
 * @param permission the node that grants it, or blank when the operator asks nothing
 */
@NullMarked
public record FloorPattern(String id, List<Weighted> parts, int tile, String permission) {

    /** The namespace a bought floor is written under, so a floor called {@code cat} is not the disc. */
    public static final String KIND = "floor";

    /**
     * One material and how much of the floor it takes.
     *
     * @param material the block, by the name the server knows it under
     * @param weight how many of the repeating slots it fills, at least one
     */
    @NullMarked
    public record Weighted(String material, int weight) {

        public Weighted {
            Objects.requireNonNull(material, "material");
            if (material.isBlank()) {
                throw new IllegalArgumentException("a part of a floor names no material");
            }
            if (weight < 1) {
                throw new IllegalArgumentException(
                        "a material that fills no slot is not part of the floor, got " + weight);
            }
        }
    }

    public FloorPattern {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(parts, "parts");
        Objects.requireNonNull(permission, "permission");
        if (id.isBlank()) {
            throw new IllegalArgumentException("a floor with no name is one nobody can ask for");
        }
        if (parts.isEmpty()) {
            throw new IllegalArgumentException("the floor '" + id + "' names no material");
        }
        if (tile < 1) {
            throw new IllegalArgumentException("a pattern square is at least one block wide, got " + tile);
        }
        id = id.toLowerCase(Locale.ROOT);
        parts = List.copyOf(parts);
    }

    /**
     * The materials laid out one slot per unit of weight, in the order they repeat.
     *
     * <p>This is the whole of what a weight means here, and it is why the plan that lays the floor needed
     * no change to learn about weights: it walks a repeating list by position and always has.
     */
    public List<String> sequence() {
        List<String> laid = new ArrayList<>();
        for (Weighted part : parts) {
            for (int slot = 0; slot < part.weight(); slot++) {
                laid.add(part.material());
            }
        }
        return List.copyOf(laid);
    }

    /** Whether the operator asked nothing for it, which is a floor every owner in the world may lay. */
    public boolean freeToAll() {
        return permission.isBlank();
    }
}
