package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;

import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;

import com.uxplima.plots.adapter.inbound.ChangedPlots;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotChangeListener implements Listener {

    private final PlotLocations where;
    private final ChangedPlots changed;

    public PlotChangeListener(PlotLocations where, ChangedPlots changed) {
        this.where = Objects.requireNonNull(where, "where");
        this.changed = Objects.requireNonNull(changed, "changed");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        record(event.getBlock().getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        record(event.getBlockPlaced().getLocation());
    }

    private void record(Location at) {
        where.plotAt(at).ifPresent(changed::changed);
    }
}
