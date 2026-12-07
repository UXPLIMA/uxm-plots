package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.Location;
import org.bukkit.block.Block;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Whether one place and another belong to the same plot.
 *
 * <p>This is the question behind every cross boundary protection. A piston, a dispenser, a flowing liquid
 * and a spreading fire all start somewhere and land somewhere else, and none of them has a player behind it
 * to ask about. So the rule is not about permission at all: a change may not leave the plot it started in.
 *
 * <p>A road is not a plot, so nothing may reach onto one and nothing on one may reach anywhere. That is
 * stricter than it needs to be for a liquid that starts on a road and stays there, and it is the right
 * default: a road that fills with lava is a road nobody can walk, and the operator who wants it can turn
 * the whole rule off.
 */
@NullMarked
public final class PlotBoundaries {

    private final PlotLocations where;

    public PlotBoundaries(PlotLocations where) {
        this.where = Objects.requireNonNull(where, "where");
    }

    /**
     * Whether a change from {@code origin} to {@code target} leaves the plot it started in.
     *
     * <p>False when neither place is in a plot world, because this plugin polices its own worlds and
     * nothing else. False when both are the same plot, which is the ordinary case and the cheap answer.
     */
    public boolean crosses(Location origin, Location target) {
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(target, "target");
        if (notOurWorld(origin) && notOurWorld(target)) {
            return false;
        }
        Optional<PlotId> from = plotAt(origin);
        Optional<PlotId> to = plotAt(target);
        // Two squares of one merged build are one plot, and water poured on one side of it flows to the other.
        return from.isEmpty() || to.isEmpty() || !where.sameBuild(from.get(), to.get());
    }

    /** The same question about two blocks, which is how most of these events hand it over. */
    public boolean crosses(Block origin, Block target) {
        return crosses(origin.getLocation(), target.getLocation());
    }

    /**
     * Whether this block is on the ring at the edge of a plot.
     *
     * <p>The edge is the wall, and the wall is the one place where what is on one side and what is on the
     * other are a block apart. A door there is a hole in the wall that closes behind whoever walked
     * through it.
     */
    public boolean onThePlotEdge(Location location) {
        Objects.requireNonNull(location, "location");
        return where.plotAt(location)
                .flatMap(where::worldOf)
                .map(spec -> spec.grid().isPlotEdge(location.getBlockX(), location.getBlockZ()))
                .orElse(false);
    }

    /** Whether this block is part of a wall its world keeps out of everybody's hands. */
    public boolean onALockedWall(Location location) {
        Objects.requireNonNull(location, "location");
        org.bukkit.@org.jspecify.annotations.Nullable World world = location.getWorld();
        return world != null && where.onALockedWall(world.getName(), location.getBlockX(), location.getBlockZ());
    }

    /** Whether this place is in a world this plugin runs at all. */
    public boolean inAPlotWorld(Location location) {
        return !notOurWorld(location);
    }

    private boolean notOurWorld(Location location) {
        return where.at(location) instanceof PlotLocations.Where.NotAPlotWorld;
    }

    private Optional<PlotId> plotAt(Location location) {
        return where.plotAt(location);
    }
}
