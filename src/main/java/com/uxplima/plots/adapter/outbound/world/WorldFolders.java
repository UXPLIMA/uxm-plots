package com.uxplima.plots.adapter.outbound.world;

import java.nio.file.Path;
import java.util.Objects;

import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.WorldCreator;

import org.jspecify.annotations.Nullable;

/**
 * Where a world keeps its files, whether or not it is loaded yet.
 *
 * <p>It used to be the world container plus the name, which is where every server before 26 put a world. A
 * server on 26 keeps every dimension inside the main level, under {@code dimensions/<namespace>/<key>}, so the
 * old answer named a folder that never exists. Nothing failed: the shape record and the pre-generation mark
 * both read "no folder" as "not generated yet", so a world's size could be changed under it and a
 * pre-generation run started from nothing on every restart.
 */
@FunctionalInterface
public interface WorldFolders {

    /** The folder {@code world} keeps its files in, which exists only once the world has been generated. */
    Path of(String world);

    /**
     * The server's own answer, read off the world's key: the key a loaded world carries, and for one that is
     * not loaded yet, the key the server gives the name it is created with.
     *
     * <p>The loaded world's key and not its name, because a world another plugin made may carry a key that is
     * not its name in lower case, and the folder follows the key.
     */
    static WorldFolders forServer(Server server) {
        Objects.requireNonNull(server, "server");
        return world -> {
            Objects.requireNonNull(world, "world");
            @Nullable World loaded = server.getWorld(world);
            NamespacedKey key = loaded != null ? loaded.getKey() : new WorldCreator(world).key();
            return server.getLevelDirectory()
                    .resolve("dimensions")
                    .resolve(key.namespace())
                    .resolve(key.value());
        };
    }
}
