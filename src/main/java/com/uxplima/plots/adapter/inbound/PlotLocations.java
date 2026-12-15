package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiPredicate;

import org.bukkit.Location;

import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;

public final class PlotLocations {

    private final PlotWorlds worlds;

    private final BiPredicate<PlotId, PlotId> joined;

    public PlotLocations(PlotWorlds worlds) {
        this(worlds, (one, other) -> false);
    }

    public PlotLocations(PlotWorlds worlds, BiPredicate<PlotId, PlotId> joined) {
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.joined = Objects.requireNonNull(joined, "joined");
    }

    public sealed interface Where {

        record NotAPlotWorld(String world) implements Where {}

        record OnARoad(PlotWorldSpec world) implements Where {}

        record InAPlot(PlotWorldSpec world, PlotId plot) implements Where {}
    }

    public Where at(Location location) {
        Objects.requireNonNull(location, "location");
        return at(location.getWorld().getName(), location.getBlockX(), location.getBlockZ());
    }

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

    private Where roadOrSeam(PlotWorldSpec spec, String name, int blockX, int blockZ) {
        List<PlotId> sides = spec.grid().between(blockX, blockZ).stream()
                .map(coordinates -> new PlotId(name, coordinates))
                .toList();
        PlotId first = sides.get(0);
        boolean oneBuild = sides.stream().skip(1).allMatch(other -> joined.test(first, other));
        return oneBuild ? new Where.InAPlot(spec, first) : new Where.OnARoad(spec);
    }

    public boolean sameBuild(PlotId one, PlotId other) {
        Objects.requireNonNull(one, "one");
        Objects.requireNonNull(other, "other");
        return one.equals(other) || joined.test(one, other);
    }

    public Optional<com.uxplima.plots.domain.world.PlotWorldSpec> worldOf(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return worlds.find(plot.world());
    }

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

    public Optional<PlotId> plotAt(String world, int blockX, int blockZ) {
        return at(world, blockX, blockZ) instanceof Where.InAPlot inside
                ? Optional.of(inside.plot())
                : Optional.empty();
    }

    public Optional<PlotId> plotAt(Location location) {
        return at(location) instanceof Where.InAPlot inside ? Optional.of(inside.plot()) : Optional.empty();
    }
}
