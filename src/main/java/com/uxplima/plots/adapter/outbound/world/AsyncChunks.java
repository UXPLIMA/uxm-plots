package com.uxplima.plots.adapter.outbound.world;

import java.util.Objects;
import java.util.function.Consumer;

import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;

import com.uxplima.plots.application.port.Chunks;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

/**
 * Asking the server to make a chunk exist, without waiting for it.
 *
 * <p>The request is made on the region that owns the chunk, which is the only thread allowed to ask about
 * it under region threading, and the server answers on its own lane. Nothing here holds the answer: a
 * chunk that has been generated is on the disk, and that is the whole of what generating ahead wanted.
 *
 * <p>A world the server does not have is skipped in silence. It is an ordinary state rather than a fault:
 * a plot world's file may be read before the world itself is loaded, and the next pass will find it.
 */
@NullMarked
public final class AsyncChunks implements Chunks {

    /** The block in the middle of a chunk, which is what names the region that owns it. */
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

    /**
     * Ask, and do not wait.
     *
     * <p>Not waiting is the point of the whole job: a pre-generator that blocked on each chunk would be the
     * server generating chunks in front of the players rather than behind them. The answer is still read,
     * because a request that failed has a reason and an empty catch is the one thing this repository will
     * not have.
     */
    @SuppressWarnings("FutureReturnValueIgnored") // waiting on it is the one thing this job must never do
    private void ask(World here, int chunkX, int chunkZ) {
        here.getChunkAtAsync(chunkX, chunkZ, true).whenComplete((chunk, failed) -> {
            if (failed != null) {
                problems.accept("the chunk " + chunkX + ", " + chunkZ + " of " + here.getName()
                        + " could not be generated: " + failed.getClass().getSimpleName());
            }
        });
    }
}
