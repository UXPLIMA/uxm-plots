package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiPredicate;

import org.bukkit.Location;

import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;

/**
 * Turns a place in the world into the plot that covers it.
 *
 * <p>Three answers, and every caller needs all three apart: a world that is not ours, a road, and a plot.
 * A listener that folds the first two together refuses on a road in a survival world, and a command that
 * folds them together tells a player to step onto a plot when there are no plots anywhere near them.
 *
 * <p>It is arithmetic and a map lookup, so it is safe to call from a region thread as often as a move event
 * fires.
 */
public final class PlotLocations {

    private final PlotWorlds worlds;

    /**
     * Whether two plots are held as one build.
     *
     * <p>A merge opens the road between its plots and the owner builds across it. Read as road, that strip
     * refused its own owner and, on a server that lets anybody build on roads, let anybody build in the
     * middle of somebody's merged plot.
     */
    private final BiPredicate<PlotId, PlotId> joined;

    /** Locations in a server with no merges, which is every test that is not about one. */
    public PlotLocations(PlotWorlds worlds) {
        this(worlds, (one, other) -> false);
    }

    public PlotLocations(PlotWorlds worlds, BiPredicate<PlotId, PlotId> joined) {
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.joined = Objects.requireNonNull(joined, "joined");
    }

    /** Where a location stands. */
    public sealed interface Where {

        /** This world holds no plots. */
        record NotAPlotWorld(String world) implements Where {}

        /** A plot world, but between the plots. */
        record OnARoad(PlotWorldSpec world) implements Where {}

        /** Inside this plot, whether or not anybody owns it. */
        record InAPlot(PlotWorldSpec world, PlotId plot) implements Where {}
    }

    /** What stands at {@code location}. */
    public Where at(Location location) {
        Objects.requireNonNull(location, "location");
        return at(location.getWorld().getName(), location.getBlockX(), location.getBlockZ());
    }

    /**
     * What stands at a column named by its world and its coordinates.
     *
     * <p>The world editor's boundary asks this way, because an edit hands over numbers and no location. It
     * asks the same question every listener asks, so the ground a merge opened is the build's for an edit as
     * much as for a hand.
     */
    public Where at(String name, int blockX, int blockZ) {
        Objects.requireNonNull(name, "name");
        Optional<PlotWorldSpec> world = worlds.find(name);
        if (world.isEmpty()) {
            return new Where.NotAPlotWorld(name);
        }
        PlotWorldSpec spec = world.get();
        return spec.grid()
                .plotAt(blockX, blockZ)
                .<Where>map(coordinates -> new Where.InAPlot(spec, new PlotId(name, coordinates)))
                .orElseGet(() -> roadOrSeam(spec, name, blockX, blockZ));
    }

    /**
     * A road, unless every plot it lies between is one build, in which case it is that build's ground.
     *
     * <p>Answered as the first of those plots. The merged view answers every one of them with the root, so
     * the square named here changes nothing anybody reads about the plot.
     */
    private Where roadOrSeam(PlotWorldSpec spec, String name, int blockX, int blockZ) {
        List<PlotId> sides = spec.grid().between(blockX, blockZ).stream()
                .map(coordinates -> new PlotId(name, coordinates))
                .toList();
        PlotId first = sides.get(0);
        boolean oneBuild = sides.stream().skip(1).allMatch(other -> joined.test(first, other));
        return oneBuild ? new Where.InAPlot(spec, first) : new Where.OnARoad(spec);
    }

    /** Whether two plots are the same build: the same plot, or two held as one. */
    public boolean sameBuild(PlotId one, PlotId other) {
        Objects.requireNonNull(one, "one");
        Objects.requireNonNull(other, "other");
        return one.equals(other) || joined.test(one, other);
    }

    /**
     * The world a plot belongs to, without asking where anybody is.
     *
     * <p>A plot id names its world, so this is a map read and never a question for the server. Whatever
     * knows which plot it means already, and only wants what the world says about it, asks this.
     */
    public Optional<com.uxplima.plots.domain.world.PlotWorldSpec> worldOf(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return worlds.find(plot.world());
    }

    /**
     * Whether this column is part of a wall its world keeps out of everybody's hands.
     *
     * <p>A world's wall is the line it drew between two builds, so by default nobody breaks it or builds
     * on it, the owner included. An operator who wants owners to join their build to the road turns
     * {@code walls-editable} on for that world.
     *
     * <p>The wall is the build's outer edge: a column of it with a column beside it, corners included, that
     * is not the same build. A side of a plot that faces another square of the same merged build is no wall,
     * because the merge took it out. The ends of the roads a merge opened are wall, because the merge built
     * the ring across them; read off each plot's own ring they were open to anybody who could build there.
     */
    public boolean onALockedWall(String world, int blockX, int blockZ) {
        if (!(at(world, blockX, blockZ) instanceof Where.InAPlot inside)
                || inside.world().wallsEditable()) {
            return false;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx != 0 || dz != 0) && !sameBuildAt(inside.plot(), world, blockX + dx, blockZ + dz)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean sameBuildAt(PlotId here, String world, int blockX, int blockZ) {
        return at(world, blockX, blockZ) instanceof Where.InAPlot next && sameBuild(here, next.plot());
    }

    /** The plot at a column named by its world and coordinates, or empty on a road or in another world. */
    public Optional<PlotId> plotAt(String world, int blockX, int blockZ) {
        return at(world, blockX, blockZ) instanceof Where.InAPlot inside
                ? Optional.of(inside.plot())
                : Optional.empty();
    }

    /** The plot at {@code location}, or empty when it is a road or another world's business. */
    public Optional<PlotId> plotAt(Location location) {
        return at(location) instanceof Where.InAPlot inside ? Optional.of(inside.plot()) : Optional.empty();
    }
}
