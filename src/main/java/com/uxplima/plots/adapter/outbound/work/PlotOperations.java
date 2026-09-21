package com.uxplima.plots.adapter.outbound.work;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import org.bukkit.Server;
import org.bukkit.World;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.work.FloorPlan;
import com.uxplima.plots.domain.work.ResetPlan;
import com.uxplima.plots.domain.work.WallPlan;
import com.uxplima.plots.domain.world.PlotTerrain;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The block operations a plot has, each one a plan handed to the queue.
 *
 * <p>It exists so that nothing above it builds a plan by hand. Every one of these needs the world, the
 * plot's square and the terrain the world was generated from, and working those out at each call site is
 * three chances to get a reset that disagrees with the generator.
 */
@NullMarked
public final class PlotOperations {

    private final Server server;
    private final PlotWorkQueue queue;

    public PlotOperations(Server server, PlotWorkQueue queue) {
        this.server = Objects.requireNonNull(server, "server");
        this.queue = Objects.requireNonNull(queue, "queue");
    }

    /**
     * Read a plot into a snapshot.
     *
     * <p>It is the same walk as a reset and it writes nothing, so it costs one pass and changes no block.
     * The snapshot is handed to {@code whenTaken} once the walk finishes, and a walk that stopped early
     * hands back nothing rather than a snapshot covering half a plot.
     *
     * @return empty when the world has gone
     */
    public Optional<Integer> snapshot(
            PlotId plot,
            PlotWorldSpec world,
            Consumer<com.uxplima.plots.domain.snapshot.BlockSnapshot> whenTaken,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        @Nullable World in = server.getWorld(world.world());
        if (in == null) {
            return Optional.empty();
        }
        PlotBounds bounds = boundsOf(plot, world);
        int lowest = world.layers().bottomY();
        int highest = in.getMaxHeight() - 1;
        ScanIntoSnapshot scan = new ScanIntoSnapshot(
                new com.uxplima.plots.domain.snapshot.SnapshotBuilder(bounds, lowest, highest), lowest, highest);
        return Optional.of(queue.submit(plot, in, bounds, scan, outcome -> {
            if (outcome.finished()) {
                whenTaken.accept(scan.build());
            }
            whenDone.accept(outcome);
        }));
    }

    /**
     * Put a snapshot back over a plot.
     *
     * <p>A snapshot is a plan like any other, so a restore is the same machinery as a reset with a
     * different source of truth.
     */
    public Optional<Integer> restore(
            PlotId plot,
            PlotWorldSpec world,
            com.uxplima.plots.domain.snapshot.BlockSnapshot snapshot,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        return submit(plot, world, from -> snapshot, whenDone);
    }

    /**
     * Put a build that was made somewhere else down on a plot.
     *
     * <p>The same machinery as a restore, with the snapshot shifted onto this plot's square and this
     * world's floor. Everything about the shifting is in the plan, which is why it can be argued about in a
     * test rather than on a server.
     */
    public Optional<Integer> show(
            PlotId plot,
            PlotWorldSpec world,
            com.uxplima.plots.domain.snapshot.BlockSnapshot snapshot,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        return submit(
                plot,
                world,
                from -> new com.uxplima.plots.domain.snapshot.MovedSnapshot(
                        snapshot, boundsOf(plot, world), world.layers().walkableY(), from.getMaxHeight() - 1),
                whenDone);
    }

    /** Whether this plot is already being worked on. */
    public boolean isBusy(PlotId plot) {
        return queue.isBusy(plot);
    }

    /**
     * Put a plot back exactly as the generator made it.
     *
     * @return empty when the world has gone, which is the one case there is nothing to do
     */
    public Optional<Integer> reset(
            PlotId plot, PlotWorldSpec world, boolean claimed, Consumer<PlotWorkQueue.Outcome> whenDone) {
        return submit(
                plot, world, from -> new ResetPlan(new PlotTerrain(world), claimed, from.getMaxHeight() - 1), whenDone);
    }

    /** Repaint the ground of a plot without touching what is standing on it. */
    public Optional<Integer> setFloor(
            PlotId plot,
            PlotWorldSpec world,
            List<String> pattern,
            int tile,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        return submit(
                plot,
                world,
                from -> new FloorPlan(boundsOf(plot, world), world.layers().topY(), pattern, tile),
                whenDone);
    }

    /**
     * Repaint the one block on top of a plot's wall.
     *
     * <p>A claim runs this. It is a few hundred blocks on a plot of half a million, which is what keeps
     * taking a plot from being a chunk rewrite.
     */
    public Optional<Integer> markClaimed(
            PlotId plot, PlotWorldSpec world, boolean claimed, Consumer<PlotWorkQueue.Outcome> whenDone) {
        return submit(
                plot,
                world,
                from -> WallPlan.justTheTop(
                        boundsOf(plot, world),
                        world.layers().topY(),
                        world.walls().topFor(claimed)),
                whenDone);
    }

    private Optional<Integer> submit(
            PlotId plot,
            PlotWorldSpec world,
            java.util.function.Function<World, com.uxplima.plots.domain.work.BlockPlan> plan,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        @Nullable World in = server.getWorld(world.world());
        if (in == null) {
            return Optional.empty();
        }
        return Optional.of(queue.submit(plot, in, boundsOf(plot, world), new ApplyPlan(plan.apply(in)), whenDone));
    }

    private static PlotBounds boundsOf(PlotId plot, PlotWorldSpec world) {
        return world.grid().bounds(plot.coordinates());
    }
}
