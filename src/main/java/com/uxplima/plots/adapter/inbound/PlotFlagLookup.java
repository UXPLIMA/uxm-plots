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

@NullMarked
public final class PlotFlagLookup {

    private final PlotLocations where;
    private final PlotRepository plots;

    private final java.util.function.BiPredicate<com.uxplima.plots.domain.PlotId, PlotFlag> unlockedByLevel;

    public PlotFlagLookup(
            PlotLocations where,
            PlotRepository plots,
            java.util.function.BiPredicate<com.uxplima.plots.domain.PlotId, PlotFlag> unlockedByLevel) {
        this.where = Objects.requireNonNull(where, "where");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.unlockedByLevel = Objects.requireNonNull(unlockedByLevel, "unlockedByLevel");
    }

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

    public boolean isOn(com.uxplima.plots.domain.PlotId plot, PlotFlag flag) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(flag, "flag");
        return where.worldOf(plot)
                .map(world -> PlotFlags.valueOf(flag, plots.find(plot), world, unlockedByLevel))
                .orElse(true);
    }

    public boolean isOff(Location location, PlotFlag flag) {
        return !isOn(location, flag);
    }

    public Optional<Plot> plotAt(Location location) {
        return where.plotAt(location).flatMap(plots::find);
    }

    public Optional<PlotWorldSpec> worldAt(Location location) {
        return switch (where.at(location)) {
            case PlotLocations.Where.NotAPlotWorld none -> Optional.empty();
            case PlotLocations.Where.OnARoad road -> Optional.of(road.world());
            case PlotLocations.Where.InAPlot inside -> Optional.of(inside.world());
        };
    }
}
