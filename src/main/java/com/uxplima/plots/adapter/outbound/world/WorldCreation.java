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

/**
 * Creates the plot worlds whose file asks for it and that the server does not already have.
 *
 * <p>Pointing a world at the generator in the server's own configuration is how every product in this market
 * asks to be set up, and it is also how a bare install ends up with a plot world file and no plot world. A
 * world file that says {@code create-world = true} is enough on its own: the world is made on start, with our
 * generator, and a world the server already loaded is left exactly as it is.
 *
 * <p>A world whose file names a block or a biome this server does not have is not created at all. A vanilla
 * world under a plot world's name would be worse than no world: players would claim plots on terrain nothing
 * about the grid describes.
 *
 * <p>A server that cannot create a world while it runs, which is what Folia answers, gets a line saying how to
 * do it by hand rather than a stack trace. The world is still ours once the server loads it, because the
 * generator is asked for by name.
 */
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

    /**
     * Create or load every world here that asks for it and is missing, and answer with the ones that are new.
     *
     * <p>Only the new ones, because the answer is what tells the caller to read the world files again, and
     * a world that was already standing had its shape read on the way in.
     */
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
        // A world made on an earlier start is on disk and not loaded, because nothing in bukkit.yml names it.
        // The same call loads it, and the line says which happened so a restart does not read as a new world.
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
