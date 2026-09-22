package com.uxplima.plots.domain.world;

import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

/**
 * One biome an owner may put on their plot, out of the world's own catalogue.
 *
 * <p><b>A catalogue and not a free field.</b> Every biome the server has is a biome somebody would type,
 * and most of them have no business on a creative plot: a nether waste sets everything on fire, a deep dark
 * spawns what lives there, and a mushroom island stops half the mobs an operator wanted. The operator
 * decides which ones exist here, the same way they decide which floors do.
 *
 * <p>It is a name and not a pattern. A floor is a list of materials because a chequerboard is a thing
 * people want; a plot has exactly one biome, and a list of them would be a plot whose grass changed colour
 * every four blocks for no reason anybody asked for.
 *
 * <p>The id is what a player types and what an unlock is written under. The biome is what the server calls
 * it, so an operator can offer {@code summer} and hand over {@code minecraft:plains} without a player ever
 * reading a namespace.
 *
 * @param id what a player types, lowered
 * @param biome the name the server knows the biome under
 * @param permission the node that grants it, or blank when the operator asks nothing
 */
@NullMarked
public record BiomeChoice(String id, String biome, String permission) {

    /** The namespace a bought biome is written under, so a biome called {@code cat} is not the disc. */
    public static final String KIND = "biome";

    public BiomeChoice {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(biome, "biome");
        Objects.requireNonNull(permission, "permission");
        if (id.isBlank()) {
            throw new IllegalArgumentException("a biome choice with no name is one nobody can ask for");
        }
        if (biome.isBlank()) {
            throw new IllegalArgumentException("the biome choice '" + id + "' names no biome");
        }
        id = id.toLowerCase(Locale.ROOT);
    }

    /** Whether the operator asked nothing for it, which is a biome every owner in the world may set. */
    public boolean freeToAll() {
        return permission.isBlank();
    }
}
