package com.uxplima.plots.adapter.outbound.world;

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
    private final Consumer<String> said;
    private final Consumer<String> problems;

    public WorldCreation(
            Server server,
            Function<String, Optional<? extends ChunkGenerator>> generators,
            Consumer<String> said,
            Consumer<String> problems) {
        this.server = Objects.requireNonNull(server, "server");
        this.generators = Objects.requireNonNull(generators, "generators");
        this.said = Objects.requireNonNull(said, "said");
        this.problems = Objects.requireNonNull(problems, "problems");
    }

    /** Create every world here that asks to be created and is missing, and answer with the ones that were. */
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
        try {
            @Nullable World made = server.createWorld(new WorldCreator(world).generator(generator.get()));
            if (made == null) {
                problems.accept("the server refused to create the world " + world);
                return false;
            }
            said.accept("created the plot world " + world);
            return true;
        } catch (UnsupportedOperationException running) {
            problems.accept("this server cannot create a world while it runs, so " + world + " was not created."
                    + " Add it to the worlds section of bukkit.yml with generator: uxmPlots and restart");
            return false;
        }
    }
}
