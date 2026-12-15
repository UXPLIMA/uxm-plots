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

@NullMarked
public final class PlotOperations {

    private final Server server;
    private final PlotWorkQueue queue;

    private final Scheduler scheduler;

    private final DesignDetailsPaster details;

    public PlotOperations(Server server, PlotWorkQueue queue, Scheduler scheduler, DesignDetailsPaster details) {
        this.server = Objects.requireNonNull(server, "server");
        this.queue = Objects.requireNonNull(queue, "queue");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.details = Objects.requireNonNull(details, "details");
    }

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

    public Optional<Integer> snapshot(
            PlotId plot,
            PlotWorldSpec world,
            Consumer<com.uxplima.plots.domain.snapshot.BlockSnapshot> whenTaken,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        return submit(plot, boundsOf(plot, world), world, whenTaken, whenDone);
    }

    public Optional<Integer> snapshotOf(
            PlotId plot,
            PlotBounds bounds,
            PlotWorldSpec world,
            Consumer<com.uxplima.plots.domain.snapshot.BlockSnapshot> whenTaken,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
        return submit(plot, bounds, world, whenTaken, whenDone);
    }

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

    public Optional<Integer> closeTheSeam(
            PlotId plot,
            PlotId neighbour,
            PlotWorldSpec world,
            java.util.function.Predicate<PlotId> stillHeld,
            Consumer<PlotWorkQueue.Outcome> whenDone) {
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

    private static PlotBounds seamBetween(PlotId plot, PlotId neighbour, PlotWorldSpec world) {
        return world.grid().seamBetween(plot.coordinates(), neighbour.coordinates());
    }

    public boolean isBusy(PlotId plot) {
        return queue.isBusy(plot);
    }

    public Optional<Integer> reset(
            PlotId plot, PlotWorldSpec world, boolean claimed, Consumer<PlotWorkQueue.Outcome> whenDone) {
        return submitWithDetails(
                plot,
                world,
                from -> new ResetPlan(new PlotTerrain(world), claimed, from.getMinHeight(), from.getMaxHeight() - 1),
                whenDone);
    }

    public Optional<Integer> clear(PlotId plot, PlotWorldSpec world, Consumer<PlotWorkQueue.Outcome> whenDone) {
        return submitWithDetails(
                plot,
                world,
                from -> new ClearPlan(new PlotTerrain(world), boundsOf(plot, world), from.getMaxHeight() - 1),
                whenDone);
    }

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
