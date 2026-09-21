package com.uxplima.plots.domain.world;

import java.util.Objects;

import org.jspecify.annotations.NullMarked;

/**
 * One band of blocks in a plot world's ground, from the bottom up.
 *
 * <p>The material is a name rather than a server type, because the domain decides what a world is made of
 * and the adapter decides whether this server knows that block. A world that names a block the server does
 * not have is a world an operator has to be told about, and telling them is not the domain's job.
 *
 * @param material the block this band is made of, as the server names it
 * @param thickness how many blocks deep the band is, at least one
 */
@NullMarked
public record WorldLayer(String material, int thickness) {

    public WorldLayer {
        Objects.requireNonNull(material, "material");
        if (material.isBlank()) {
            throw new IllegalArgumentException("a layer names no material");
        }
        if (thickness < 1) {
            throw new IllegalArgumentException("a layer is at least one block deep, got " + thickness);
        }
    }
}
