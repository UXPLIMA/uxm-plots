package com.uxplima.plots.adapter.outbound.work;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Biome;

import com.uxplima.plots.adapter.outbound.world.Biomes;
import com.uxplima.plots.adapter.outbound.world.DesignDetailsPaster;
import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.work.BlockPlan;
import com.uxplima.plots.domain.work.ClearPlan;
import com.uxplima.plots.domain.work.FloorPlan;
import com.uxplima.plots.domain.work.GroundPlan;
import com.uxplima.plots.domain.work.ResetPlan;
import com.uxplima.plots.domain.work.WallPlan;
import com.uxplima.plots.domain.world.PlotTerrain;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.Surface;
import com.uxplima.uxmlib.scheduler.Scheduler;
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

    /** Only the biome verb needs it, to send the plot's chunks again from the regions that own them. */
    private final Scheduler scheduler;

    /** Lays a design's signs and block entities back after its blocks are put back. */
    private final DesignDetailsPaster details;

    public PlotOperations(Server server, PlotWorkQueue queue, Scheduler scheduler, DesignDetailsPaster details) {
        this.server = Objects.requireNonNull(server, "server");
        this.queue = Objects.requireNonNull(queue, "queue");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.details = Objects.requireNonNull(details, "details");
    }

    /**
     * The same answer once the walk is done, after the design's block entities in {@code bounds} are laid
     * again: a reset that put a lamp post back should put its sign back with it.
     */
    private Consumer<PlotWorkQueue.Outcome> thenDetails(
            World in, PlotWorldSpec world, PlotBounds bounds, Consumer<PlotWorkQueue.Outcome> whenDone) {
        if (world.design().isEmpty()) {
            return whenDone;
        }
        return outcome -> {
            if (outcome.finished()) {
                details.into(in, world, bounds);
            }
            whenDone.accept(outcome);
        };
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
        return submit(plot, boundsOf(plot, world), world, whenTaken, whenDone);
    }

    /**
     * A picture of any rectangle of a plot world: a plot, or the road or crossing a merge opened.
     *
     * <p>Queued under the plot it belongs to, so it waits behind whatever else that build has running.
     *
     * @return empty when the world has gone
     */
    public Optional<Integer> snapshotOf(
            PlotId plot,
            PlotBounds bounds,
            PlotWorldSpec world,
            Consumer<com.uxplima.plots.domain.snapshot.BlockSnapshot> whenTaken,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        return submit(plot, bounds, world, whenTaken, whenDone);
    }

    /** A walk over one rectangle that reads it into a picture. */
    private Optional<Integer> submit(
            PlotId plot,
            PlotBounds bounds,
            PlotWorldSpec world,
            Consumer<com.uxplima.plots.domain.snapshot.BlockSnapshot> whenTaken,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        @Nullable World in = server.getWorld(world.world());
        if (in == null) {
            return Optional.empty();
        }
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
     *
     * <p>The walk follows the picture and not the plot it is queued under. A picture of one plot is that
     * plot's square; a piece of a merged build's picture may be the road or the crossing between its plots,
     * which no plot's square holds.
     */
    public Optional<Integer> restore(
            PlotId plot,
            PlotWorldSpec world,
            com.uxplima.plots.domain.snapshot.BlockSnapshot snapshot,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        @Nullable World in = server.getWorld(world.world());
        if (in == null) {
            return Optional.empty();
        }
        return Optional.of(queue.submit(plot, in, snapshot.bounds(), new ApplyPlan(snapshot), whenDone));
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

    /**
     * Take the road and the walls out from between two plots that are now one.
     *
     * <p>Submitted against the strip rather than against either plot, so the queue walks the seam and
     * nothing else. The builds on both sides are untouched: a merge that flattened what somebody had built
     * against the wall would be unforgivable.
     *
     * @param waitsIn the plot whose queue the work waits in, which is the build's root for every road and
     *     crossing of one build. The work of three quick merges writes the same blocks, and in three plots'
     *     queues it ran side by side and an older merge's wall landed on ground a newer one had opened
     */
    public Optional<Integer> openTheSeam(
            PlotId waitsIn,
            PlotId plot,
            PlotId neighbour,
            java.util.Collection<PlotId> build,
            PlotWorldSpec world,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        @Nullable World in = server.getWorld(world.world());
        if (in == null) {
            return Optional.empty();
        }
        PlotBounds both = world.grid().bounds(plot.coordinates(), neighbour.coordinates());
        com.uxplima.plots.domain.work.MergePlan plan = new com.uxplima.plots.domain.work.MergePlan(
                new PlotTerrain(world),
                seamBetween(plot, neighbour, world),
                in.getMaxHeight() - 1,
                piecesOf(build, world));
        return Optional.of(queue.submit(waitsIn, in, both, new ApplyPlan(plan), whenDone));
    }

    /**
     * Put the road and the walls back between two plots that are separate again.
     *
     * <p>The generator's own answer over the whole pair, which paints the road, both walls and the plot
     * ground on either side of them. Only the ground is touched, because the plan stops at the wall top:
     * the houses stay, and a house built across the seam gets a road through it, which is what unmerging
     * means and is the owner's to sort out.
     */
    public Optional<Integer> closeTheSeam(
            PlotId plot,
            PlotId neighbour,
            PlotWorldSpec world,
            java.util.function.Predicate<PlotId> stillHeld,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        // Asked of each wall's own plot when the walk reaches it, which is after whatever broke the group up
        // has written who holds what.
        java.util.function.Predicate<com.uxplima.plots.domain.PlotCoordinates> claimed =
                square -> stillHeld.test(new PlotId(world.world(), square));
        @Nullable World in = server.getWorld(world.world());
        if (in == null) {
            return Optional.empty();
        }
        PlotBounds seam = seamBetween(plot, neighbour, world);
        return Optional.of(queue.submit(
                plot,
                in,
                seam,
                new ApplyPlan(new com.uxplima.plots.domain.work.SeamPlan(new PlotTerrain(world), seam, claimed)),
                thenDetails(in, world, seam, whenDone)));
    }

    /**
     * Take the road out of the crossing where four plots of one build meet, as a seam is taken out.
     *
     * <p>With the ring of blocks round it: the ends of the four roads and the four plot corners that meet
     * there. While the crossing was outside the build a merge wrote the wall across them, and now that it is
     * inside they are ground.
     *
     * @param waitsIn the plot whose queue the work waits in, as for {@link #openTheSeam}
     * @return empty when the world has gone or the grid has no roads
     */
    public Optional<Integer> openTheCrossing(
            PlotId waitsIn,
            PlotId corner,
            java.util.Collection<PlotId> build,
            PlotWorldSpec world,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        @Nullable World in = server.getWorld(world.world());
        Optional<PlotBounds> crossing =
                world.grid().crossingAfter(corner.coordinates()).map(road -> road.grownBy(1));
        if (in == null || crossing.isEmpty()) {
            return Optional.empty();
        }
        com.uxplima.plots.domain.work.MergePlan plan = new com.uxplima.plots.domain.work.MergePlan(
                new PlotTerrain(world), crossing.get(), in.getMaxHeight() - 1, piecesOf(build, world));
        return Optional.of(queue.submit(waitsIn, in, crossing.get(), new ApplyPlan(plan), whenDone));
    }

    private static List<PlotBounds> piecesOf(java.util.Collection<PlotId> build, PlotWorldSpec world) {
        return world.grid().piecesOf(build.stream().map(PlotId::coordinates).toList());
    }

    /**
     * Put the road back in the crossing where four plots that were one build meet, as a seam is put back.
     *
     * @return empty when the world has gone or the grid has no roads
     */
    public Optional<Integer> closeTheCrossing(
            PlotId corner, PlotWorldSpec world, boolean claimed, Consumer<PlotWorkQueue.Outcome> whenDone) {
        @Nullable World in = server.getWorld(world.world());
        Optional<PlotBounds> crossing = world.grid().crossingAfter(corner.coordinates());
        if (in == null || crossing.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(queue.submit(
                corner,
                in,
                crossing.get(),
                new ApplyPlan(
                        new com.uxplima.plots.domain.work.SeamPlan(new PlotTerrain(world), crossing.get(), claimed)),
                thenDetails(in, world, crossing.get(), whenDone)));
    }

    /** The road and the two walls between two plots next door to each other, and nothing of either plot. */
    private static PlotBounds seamBetween(PlotId plot, PlotId neighbour, PlotWorldSpec world) {
        return world.grid().seamBetween(plot.coordinates(), neighbour.coordinates());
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
        return submitWithDetails(
                plot,
                world,
                from -> new ResetPlan(new PlotTerrain(world), claimed, from.getMinHeight(), from.getMaxHeight() - 1),
                whenDone);
    }

    /**
     * Take down what somebody built and leave the ground they laid.
     *
     * <p>Not a reset. A reset writes the walls and the ground back too, so an owner who had laid their own
     * floor would lose it every time they wanted to start their build again.
     *
     * @return empty when the world has gone
     */
    public Optional<Integer> clear(PlotId plot, PlotWorldSpec world, Consumer<PlotWorkQueue.Outcome> whenDone) {
        return submitWithDetails(
                plot,
                world,
                from -> new ClearPlan(new PlotTerrain(world), boundsOf(plot, world), from.getMaxHeight() - 1),
                whenDone);
    }

    /**
     * Repaint one face of a plot, without touching what is standing on it.
     *
     * <p>One method for the three faces. A floor, a wall and a border differ only in which shape the
     * pattern is laid over, and the shape is the plan's business rather than this one's: three methods here
     * would be three places to get the height wrong, and the height is the thing nobody checks by reading.
     *
     * <p>Over the whole build: every piece of it walked, each against the shape of all of them, so a merged
     * build's wall goes round its edge and its floor runs across its opened roads. {@code whenDone} hears once,
     * when the last piece is down, with the pieces added together.
     *
     * @param pattern the materials in the order they repeat, which is a weighted pattern already laid out
     * @param squares every plot of the build, which is the one plot when it is not merged
     * @return empty when the world has gone
     */
    public Optional<Integer> setSurface(
            PlotId plot,
            PlotWorldSpec world,
            Surface surface,
            List<String> pattern,
            int tile,
            java.util.Collection<com.uxplima.plots.domain.PlotCoordinates> squares,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        @Nullable World in = server.getWorld(world.world());
        if (in == null) {
            return Optional.empty();
        }
        List<PlotBounds> pieces = world.grid().piecesOf(squares);
        com.uxplima.plots.domain.BuildShape shape = new com.uxplima.plots.domain.BuildShape(pieces);
        Consumer<PlotWorkQueue.Outcome> together = together(plot, pieces.size(), whenDone);
        Optional<Integer> queued = Optional.empty();
        for (PlotBounds piece : pieces) {
            queued = Optional.of(queue.submit(
                    plot, in, piece, new ApplyPlan(plan(piece, shape, world, surface, pattern, tile)), together));
        }
        return queued;
    }

    /** One outcome for several pieces: the counts added, finished only when every piece finished. */
    private static Consumer<PlotWorkQueue.Outcome> together(
            PlotId plot, int pieces, Consumer<PlotWorkQueue.Outcome> whenDone) {
        java.util.concurrent.atomic.AtomicInteger left = new java.util.concurrent.atomic.AtomicInteger(pieces);
        java.util.concurrent.atomic.AtomicLong looked = new java.util.concurrent.atomic.AtomicLong();
        java.util.concurrent.atomic.AtomicLong changed = new java.util.concurrent.atomic.AtomicLong();
        java.util.concurrent.atomic.AtomicBoolean whole = new java.util.concurrent.atomic.AtomicBoolean(true);
        return outcome -> {
            looked.addAndGet(outcome.blocksLookedAt());
            changed.addAndGet(outcome.blocksChanged());
            if (!outcome.finished()) {
                whole.set(false);
            }
            if (left.decrementAndGet() == 0) {
                whenDone.accept(new PlotWorkQueue.Outcome(plot, looked.get(), changed.get(), whole.get()));
            }
        };
    }

    /** Which shape a face is, which is the whole of what tells the three apart. */
    private static BlockPlan plan(
            PlotBounds piece,
            com.uxplima.plots.domain.BuildShape shape,
            PlotWorldSpec world,
            Surface surface,
            List<String> pattern,
            int tile) {
        int ground = world.layers().topY();
        return switch (surface) {
            case FLOOR -> new FloorPlan(piece, ground, pattern, tile, shape);
            case WALL -> new WallPlan(piece, ground, pattern, List.of(), tile, shape);
            case BORDER -> new WallPlan(piece, ground, List.of(), pattern, tile, shape);
            case GROUND -> new GroundPlan(piece, world.layers().bottomY(), ground, pattern, tile, shape);
        };
    }

    /**
     * Put one biome on a whole plot.
     *
     * <p>Not a plan, because a biome is not what a position is made of. It goes through the same queue all
     * the same: it is the same walk over the same plot on the same regions, and a verb that ran outside the
     * queue would be a verb that could run while a reset was halfway through the same ground.
     *
     * <p>The chunks are refreshed when it finishes, or everybody standing there keeps seeing the old colour
     * until they log out. A biome change nobody can see is the same as no biome change.
     *
     * <p>Over the whole build, every piece of it, as a face is laid: a biome set on the square underfoot
     * left the rest of a merged build, and the roads it opened, the colour they were.
     *
     * @param squares every plot of the build, which is the one plot when it is not merged
     * @return empty when the world has gone, or when the server has no biome by that name
     */
    public Optional<Integer> setBiome(
            PlotId plot,
            PlotWorldSpec world,
            String biome,
            java.util.Collection<com.uxplima.plots.domain.PlotCoordinates> squares,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        Optional<Biome> wanted = Biomes.named(biome);
        if (wanted.isEmpty()) {
            return Optional.empty();
        }
        @Nullable World in = server.getWorld(world.world());
        if (in == null) {
            return Optional.empty();
        }
        List<PlotBounds> pieces = world.grid().piecesOf(squares);
        Consumer<PlotWorkQueue.Outcome> together = together(plot, pieces.size(), whenDone);
        Optional<Integer> queued = Optional.empty();
        for (PlotBounds piece : pieces) {
            queued = Optional.of(queue.submit(
                    plot, in, piece, new SetBiome(piece, world.layers().topY(), wanted.get()), done -> {
                        showTheNewColour(in, piece);
                        together.accept(done);
                    }));
        }
        return queued;
    }

    /**
     * Send the plot's chunks again, so the colour changes for whoever is standing on it.
     *
     * <p>Each chunk from the region that owns it, and never from here. This runs on whichever region
     * finished the last batch of the walk, and reaching into a chunk another thread owns is the one thing
     * Folia does not forgive.
     */
    private void showTheNewColour(World in, PlotBounds bounds) {
        for (int chunkX = bounds.minX() >> 4; chunkX <= bounds.maxX() >> 4; chunkX++) {
            for (int chunkZ = bounds.minZ() >> 4; chunkZ <= bounds.maxZ() >> 4; chunkZ++) {
                int thisX = chunkX;
                int thisZ = chunkZ;
                Location corner = new Location(in, (thisX << 4) + 8, 0, (thisZ << 4) + 8);
                scheduler.region(corner, () -> in.refreshChunk(thisX, thisZ));
            }
        }
    }

    /**
     * Repaint the claim markers on a plot's edge: the one block on top of its wall, or a design's own.
     *
     * <p>A claim runs this. It is a few hundred blocks on a plot of half a million, which is what keeps
     * taking a plot from being a chunk rewrite.
     */
    public Optional<Integer> markClaimed(
            PlotId plot, PlotWorldSpec world, boolean claimed, Consumer<PlotWorkQueue.Outcome> whenDone) {
        return submit(
                plot,
                world,
                from -> world.design().isEmpty()
                        ? WallPlan.justTheTop(
                                boundsOf(plot, world),
                                world.layers().topY(),
                                world.walls().topFor(claimed))
                        : new com.uxplima.plots.domain.work.MarkerPlan(
                                new PlotTerrain(world), boundsOf(plot, world), claimed),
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

    /** A plan over one plot that puts a design's blocks back, and then its block entities. */
    private Optional<Integer> submitWithDetails(
            PlotId plot,
            PlotWorldSpec world,
            java.util.function.Function<World, com.uxplima.plots.domain.work.BlockPlan> plan,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        @Nullable World in = server.getWorld(world.world());
        if (in == null) {
            return Optional.empty();
        }
        PlotBounds bounds = boundsOf(plot, world);
        return Optional.of(queue.submit(
                plot, in, bounds, new ApplyPlan(plan.apply(in)), thenDetails(in, world, bounds, whenDone)));
    }

    private static PlotBounds boundsOf(PlotId plot, PlotWorldSpec world) {
        return world.grid().bounds(plot.coordinates());
    }
}
