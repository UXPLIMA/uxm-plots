package com.uxplima.plots.domain.world;

import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record BiomeChoice(String id, String biome, String permission) {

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

    public boolean freeToAll() {
        return permission.isBlank();
    }
}
