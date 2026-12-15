package com.uxplima.plots.adapter.outbound.world;

import java.nio.file.Path;
import java.util.Objects;

import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.WorldCreator;

import org.jspecify.annotations.Nullable;

@FunctionalInterface
public interface WorldFolders {

    Path of(String world);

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
