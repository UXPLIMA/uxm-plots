package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.Location;
import org.bukkit.block.Block;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotBoundaries {

    private final PlotLocations where;

    public PlotBoundaries(PlotLocations where) {
        this.where = Objects.requireNonNull(where, "where");
    }

    public boolean crosses(Location origin, Location target) {
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(target, "target");
        if (notOurWorld(origin) && notOurWorld(target)) {
            return false;
        }
        Optional<PlotId> from = plotAt(origin);
        Optional<PlotId> to = plotAt(target);
        return from.isEmpty() || to.isEmpty() || !where.sameBuild(from.get(), to.get());
    }

    public boolean crosses(Block origin, Block target) {
        return crosses(origin.getLocation(), target.getLocation());
    }

    public boolean onThePlotEdge(Location location) {
        Objects.requireNonNull(location, "location");
        return where.plotAt(location)
                .flatMap(where::worldOf)
                .map(spec -> spec.grid().isPlotEdge(location.getBlockX(), location.getBlockZ()))
                .orElse(false);
    }

    public boolean onALockedWall(Location location) {
        Objects.requireNonNull(location, "location");
        org.bukkit.@org.jspecify.annotations.Nullable World world = location.getWorld();
        return world != null && where.onALockedWall(world.getName(), location.getBlockX(), location.getBlockZ());
    }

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
