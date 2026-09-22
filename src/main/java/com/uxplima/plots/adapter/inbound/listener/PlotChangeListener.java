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

/**
 * Notices that somebody built on a plot, so the timer knows which ones are worth photographing.
 *
 * <p><b>At {@code MONITOR} and skipping what was cancelled.</b> Every other listener in this plugin is at
 * {@code LOW} and decides something; this one decides nothing and only wants to know what actually
 * happened. A plot recorded because somebody tried to place a block they were refused would be a plot
 * photographed for a build that never went down.
 *
 * <p>It does no lookup beyond the grid. Which plot a block is on is arithmetic on its coordinates, so this
 * costs the same whether the plot is claimed, empty or does not exist, and the sweep decides the rest.
 */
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
