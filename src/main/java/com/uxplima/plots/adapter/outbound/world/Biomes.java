package com.uxplima.plots.adapter.outbound.world;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.NamespacedKey;
import org.bukkit.block.Biome;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class Biomes {

    private Biomes() {}

    public static Optional<Biome> named(String name) {
        Objects.requireNonNull(name, "name");
        NamespacedKey key = NamespacedKey.fromString(name.trim().toLowerCase(Locale.ROOT));
        if (key == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(
                RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).get(key));
    }
}
