package com.uxplima.plots.domain.world;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * What a plot world is made of, from the bottom of the world to the surface.
 *
 * <p>The bands are written bottom first, the way an operator thinks about them: bedrock, then filler, then
 * the block a player builds on. The surface is wherever they add up to, so adding a band raises the world
 * rather than leaving a hole, and nothing else in the plugin carries a hard coded height.
 *
 * <p>This is the answer to the one question the generator asks a few million times: what block goes at this
 * height. It is a lookup into a small array and it names no server type, so the whole of it is proved
 * without a world.
 *
 * @param bottomY the lowest block the world holds, which is where the first band starts
 * @param bands the bands, bottom first, at least one
 */
@NullMarked
public record WorldLayers(int bottomY, List<WorldLayer> bands) {

    public WorldLayers {
        Objects.requireNonNull(bands, "bands");
        if (bands.isEmpty()) {
            throw new IllegalArgumentException("a plot world is made of at least one layer");
        }
        bands = List.copyOf(bands);
        long height = 0;
        for (WorldLayer band : bands) {
            height += band.thickness();
        }
        if (bottomY + height - 1 > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("the layers add up to a world taller than the world can be");
        }
    }

    /** How many blocks the bands add up to. */
    public int height() {
        int height = 0;
        for (WorldLayer band : bands) {
            height += band.thickness();
        }
        return height;
    }

    /**
     * The height a player stands on, which is the block above the topmost band.
     *
     * <p>A plot's ground is the last band, so the surface a player walks on is one above it. Everything that
     * asks "where do I put a wall, a hologram or a player" asks this rather than counting the bands again.
     */
    public int walkableY() {
        return topY() + 1;
    }

    /** The topmost block of the ground, which is the block a player stands on top of. */
    public int topY() {
        return bottomY + height() - 1;
    }

    /**
     * The material at a height, or empty when the height is above the ground or below the world.
     *
     * <p>Empty means air rather than an error. A generator asks about every height in the column and most of
     * them are above the ground.
     */
    public Optional<String> materialAt(int y) {
        if (y < bottomY || y > topY()) {
            return Optional.empty();
        }
        int remaining = y - bottomY;
        for (WorldLayer band : bands) {
            if (remaining < band.thickness()) {
                return Optional.of(band.material());
            }
            remaining -= band.thickness();
        }
        throw new IllegalStateException("the layers do not cover y " + y + ", which the bounds check allowed");
    }

    /** The material of the topmost band, which is what an untouched plot is floored with. */
    public String surfaceMaterial() {
        return bands.get(bands.size() - 1).material();
    }
}
