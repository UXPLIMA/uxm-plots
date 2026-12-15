package com.uxplima.plots.domain.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record BlockPattern(String id, List<Weighted> parts, int tile, String permission) {

    @NullMarked
    public record Weighted(String material, int weight) {

        public Weighted {
            Objects.requireNonNull(material, "material");
            if (material.isBlank()) {
                throw new IllegalArgumentException("a part of a pattern names no material");
            }
            if (weight < 1) {
                throw new IllegalArgumentException(
                        "a material that fills no slot is not part of the pattern, got " + weight);
            }
        }
    }

    public BlockPattern {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(parts, "parts");
        Objects.requireNonNull(permission, "permission");
        if (id.isBlank()) {
            throw new IllegalArgumentException("a pattern with no name is one nobody can ask for");
        }
        if (parts.isEmpty()) {
            throw new IllegalArgumentException("the pattern '" + id + "' names no material");
        }
        if (tile < 1) {
            throw new IllegalArgumentException("a pattern square is at least one block wide, got " + tile);
        }
        id = id.toLowerCase(Locale.ROOT);
        parts = List.copyOf(parts);
    }

    public List<String> sequence() {
        List<String> laid = new ArrayList<>();
        for (Weighted part : parts) {
            for (int slot = 0; slot < part.weight(); slot++) {
                laid.add(part.material());
            }
        }
        return List.copyOf(laid);
    }

    public boolean freeToAll() {
        return permission.isBlank();
    }
}
