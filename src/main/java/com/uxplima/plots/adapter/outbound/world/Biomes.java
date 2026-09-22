package com.uxplima.plots.adapter.outbound.world;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.NamespacedKey;
import org.bukkit.block.Biome;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;

import org.jspecify.annotations.NullMarked;

/**
 * The one place a biome name becomes a biome.
 *
 * <p>Two things ask: the generator, which needs the world's own biome before a chunk exists, and the verb
 * that puts a biome on one plot. Written twice they would drift, and the drift would be about namespaces:
 * one of them accepting {@code plains} and the other insisting on {@code minecraft:plains} is the kind of
 * difference an operator finds by writing a world file that works and a catalogue entry that does not.
 *
 * <p>Read through the registry access rather than the {@code Registry} constant, which Paper deprecated:
 * the constant reads a registry fixed at class load, and a biome can come from a data pack.
 */
@NullMarked
public final class Biomes {

    private Biomes() {}

    /** The biome the server knows by that name, or nothing when it knows none. */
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
