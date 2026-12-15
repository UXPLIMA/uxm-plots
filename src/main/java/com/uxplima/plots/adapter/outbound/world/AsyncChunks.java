package com.uxplima.plots.adapter.outbound.world;

import java.util.Objects;
import java.util.function.Consumer;

import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;

import com.uxplima.plots.application.port.Chunks;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class AsyncChunks implements Chunks {

    private static final int MIDDLE = 8;

    private static final int CHUNK = 16;

    private final Server server;
    private final Scheduler scheduler;
    private final Consumer<String> problems;

    public AsyncChunks(Server server, Scheduler scheduler, Consumer<String> problems) {
        this.server = Objects.requireNonNull(server, "server");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.problems = Objects.requireNonNull(problems, "problems");
    }

    @Override
    public void generate(String world, int chunkX, int chunkZ) {
        Objects.requireNonNull(world, "world");
        World here = server.getWorld(world);
        if (here == null) {
            return;
        }
        Location at = new Location(here, (double) chunkX * CHUNK + MIDDLE, 0.0d, (double) chunkZ * CHUNK + MIDDLE);
        scheduler.region(at, () -> ask(here, chunkX, chunkZ));
    }

    @SuppressWarnings("FutureReturnValueIgnored")
    private void ask(World here, int chunkX, int chunkZ) {
        here.getChunkAtAsync(chunkX, chunkZ, true).whenComplete((chunk, failed) -> {
            if (failed != null) {
                problems.accept("the chunk " + chunkX + ", " + chunkZ + " of " + here.getName()
                        + " could not be generated: " + failed.getClass().getSimpleName());
            }
        });
    }
}
