package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.Location;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotFlags;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;

/**
 * What a flag is at a place in the world.
 *
 * <p>Every flag listener asks this and none of them works out the three layers for itself. The layers are
 * the plot's own setting, the world's default and the flag's shipped value, and a listener that resolved
 * them by hand would be a listener with its own idea of what a flag means.
 *
 * <p>A world this plugin does not run answers on for everything. This plugin polices its own worlds, and a
 * survival world where fire suddenly stopped spreading because a plot plugin was installed would be a
 * surprise nobody asked for.
 *
 * <p>It reads two maps and nothing else, so it is safe on the region thread a block event arrives on.
 */
@NullMarked
public final class PlotFlagLookup {

    private final PlotLocations where;
    private final PlotRepository plots;

    /**
     * Whether a plot has earned its own answer for a flag its world locks.
     *
     * <p>Every reader in this plugin comes through here, so this is the one place the question has to be
     * answered. Without it a plot that earned the unlock had the flag written, shown as set, and ignored
     * by everything that reads it.
     */
    private final java.util.function.BiPredicate<com.uxplima.plots.domain.PlotId, PlotFlag> unlockedByLevel;

    public PlotFlagLookup(
            PlotLocations where,
            PlotRepository plots,
            java.util.function.BiPredicate<com.uxplima.plots.domain.PlotId, PlotFlag> unlockedByLevel) {
        this.where = Objects.requireNonNull(where, "where");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.unlockedByLevel = Objects.requireNonNull(unlockedByLevel, "unlockedByLevel");
    }

    /** Whether {@code flag} is on at {@code location}. */
    public boolean isOn(Location location, PlotFlag flag) {
        Objects.requireNonNull(location, "location");
        Objects.requireNonNull(flag, "flag");
        return switch (where.at(location)) {
            case PlotLocations.Where.NotAPlotWorld none -> true;
            case PlotLocations.Where.OnARoad road ->
                PlotFlags.valueOf(flag, Optional.empty(), road.world(), unlockedByLevel);
            case PlotLocations.Where.InAPlot inside ->
                PlotFlags.valueOf(flag, plots.find(inside.plot()), inside.world(), unlockedByLevel);
        };
    }

    /**
     * Whether {@code flag} is on for one plot, named rather than stood in.
     *
     * <p>The chat listener asks this: it knows which plot somebody is talking to from the presence tracker
     * and must not ask the server where they are, because it runs on the chat thread and a location read
     * across regions throws on Folia.
     */
    public boolean isOn(com.uxplima.plots.domain.PlotId plot, PlotFlag flag) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(flag, "flag");
        return where.worldOf(plot)
                .map(world -> PlotFlags.valueOf(flag, plots.find(plot), world, unlockedByLevel))
                .orElse(true);
    }

    /** Whether {@code flag} is off at {@code location}, which is what a listener usually asks. */
    public boolean isOff(Location location, PlotFlag flag) {
        return !isOn(location, flag);
    }

    /** The plot at this place, when there is one and somebody owns it. */
    public Optional<Plot> plotAt(Location location) {
        return where.plotAt(location).flatMap(plots::find);
    }

    /** The plot world at this place, when it is one of ours. */
    public Optional<PlotWorldSpec> worldAt(Location location) {
        return switch (where.at(location)) {
            case PlotLocations.Where.NotAPlotWorld none -> Optional.empty();
            case PlotLocations.Where.OnARoad road -> Optional.of(road.world());
            case PlotLocations.Where.InAPlot inside -> Optional.of(inside.world());
        };
    }
}
