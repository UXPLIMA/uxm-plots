package com.uxplima.plots.adapter.outbound.world;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.generator.ChunkGenerator;

import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.Nullable;

public final class WorldCreation {

    private final Server server;
    private final Function<String, Optional<? extends ChunkGenerator>> generators;
    private final WorldFolders folders;
    private final Consumer<String> said;
    private final Consumer<String> problems;

    public WorldCreation(
            Server server,
            Function<String, Optional<? extends ChunkGenerator>> generators,
            WorldFolders folders,
            Consumer<String> said,
            Consumer<String> problems) {
        this.server = Objects.requireNonNull(server, "server");
        this.generators = Objects.requireNonNull(generators, "generators");
        this.folders = Objects.requireNonNull(folders, "folders");
        this.said = Objects.requireNonNull(said, "said");
        this.problems = Objects.requireNonNull(problems, "problems");
    }

    public List<String> createMissing(List<PlotWorldSpec> worlds) {
        Objects.requireNonNull(worlds, "worlds");
        List<String> created = new ArrayList<>();
        for (PlotWorldSpec spec : worlds) {
            if (spec.createWorld() && server.getWorld(spec.world()) == null && create(spec.world())) {
                created.add(spec.world());
            }
        }
        return List.copyOf(created);
    }

    private boolean create(String world) {
        Optional<? extends ChunkGenerator> generator = generators.apply(world);
        if (generator.isEmpty()) {
            problems.accept("the world " + world + " asks to be created, and it is not, because its file"
                    + " describes ground this server cannot generate");
            return false;
        }
        boolean standing = Files.isDirectory(folders.of(world));
        try {
            @Nullable World made = server.createWorld(new WorldCreator(world).generator(generator.get()));
            if (made == null) {
                problems.accept("the server refused to create the world " + world);
                return false;
            }
            said.accept((standing ? "loaded the plot world " : "created the plot world ") + world);
            return !standing;
        } catch (UnsupportedOperationException running) {
            problems.accept("this server cannot create a world while it runs, so " + world + " was not created."
                    + " Add it to the worlds section of bukkit.yml with generator: uxmPlots and restart");
            return false;
        }
    }
}
