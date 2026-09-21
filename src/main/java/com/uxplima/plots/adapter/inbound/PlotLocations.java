package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;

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

    public PlotLocations(PlotWorlds worlds) {
        this.worlds = Objects.requireNonNull(worlds, "worlds");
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
        String name = location.getWorld().getName();
        Optional<PlotWorldSpec> world = worlds.find(name);
        if (world.isEmpty()) {
            return new Where.NotAPlotWorld(name);
        }
        PlotWorldSpec spec = world.get();
        return spec.grid()
                .plotAt(location.getBlockX(), location.getBlockZ())
                .<Where>map(coordinates -> new Where.InAPlot(spec, new PlotId(name, coordinates)))
                .orElseGet(() -> new Where.OnARoad(spec));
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

    /** The plot at {@code location}, or empty when it is a road or another world's business. */
    public Optional<PlotId> plotAt(Location location) {
        return at(location) instanceof Where.InAPlot inside ? Optional.of(inside.plot()) : Optional.empty();
    }
}
