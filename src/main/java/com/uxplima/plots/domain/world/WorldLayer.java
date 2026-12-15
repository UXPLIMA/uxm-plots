package com.uxplima.plots.domain.world;

import java.util.Objects;

import org.jspecify.annotations.NullMarked;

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
