package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.inbound.RedstoneLimiter;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;

public final class WorldFlagListener implements Listener {

    private final PlotFlagLookup flags;
    private final PlotLocations where;
    private final RedstoneLimiter redstone;

    public WorldFlagListener(PlotFlagLookup flags, PlotLocations where, RedstoneLimiter redstone) {
        this.flags = Objects.requireNonNull(flags, "flags");
        this.where = Objects.requireNonNull(where, "where");
        this.redstone = Objects.requireNonNull(redstone, "redstone");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onRedstone(BlockRedstoneEvent event) {
        Location at = event.getBlock().getLocation();
        if (flags.isOff(at, PlotFlag.REDSTONE)) {
            event.setNewCurrent(event.getOldCurrent());
            return;
        }
        if (paused(at)) {
            event.setNewCurrent(event.getOldCurrent());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPistonOut(org.bukkit.event.block.BlockPistonExtendEvent event) {
        if (paused(event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPistonIn(org.bukkit.event.block.BlockPistonRetractEvent event) {
        if (paused(event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    private boolean paused(Location at) {
        return countedAs(at).map(plot -> !redstone.allow(plot)).orElse(false);
    }

    private Optional<PlotId> countedAs(Location at) {
        return flags.plotAt(at).map(Plot::id).or(() -> where.plotAt(at));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        Block from = event.getBlock();
        PlotFlag needed = from.getType() == Material.LAVA ? PlotFlag.LAVA_FLOW : PlotFlag.WATER_FLOW;
        if (flags.isOff(event.getToBlock().getLocation(), needed)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent event) {
        PlotFlag needed = spreadFlagOf(event.getSource());
        if (flags.isOff(event.getBlock().getLocation(), needed)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        boolean spreading = event.getCause() == BlockIgniteEvent.IgniteCause.SPREAD
                || event.getCause() == BlockIgniteEvent.IgniteCause.LAVA;
        if (spreading && flags.isOff(event.getBlock().getLocation(), PlotFlag.FIRE_SPREAD)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onGrow(BlockGrowEvent event) {
        if (flags.isOff(event.getBlock().getLocation(), PlotFlag.CROP_GROW)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onLeafDecay(LeavesDecayEvent event) {
        if (flags.isOff(event.getBlock().getLocation(), PlotFlag.LEAF_DECAY)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onForm(BlockFormEvent event) {
        Material becoming = event.getNewState().getType();
        PlotFlag needed =
                becoming == Material.SNOW || becoming == Material.SNOW_BLOCK ? PlotFlag.SNOW_FORM : PlotFlag.ICE_FORM;
        if (flags.isOff(event.getBlock().getLocation(), needed)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.CUSTOM
                || event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG) {
            return;
        }
        if (flags.isOff(event.getLocation(), PlotFlag.MOB_SPAWNING)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTntPlace(BlockPlaceEvent event) {
        if (event.getBlockPlaced().getType() == Material.TNT
                && flags.isOff(event.getBlockPlaced().getLocation(), PlotFlag.TNT_PLACING)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> flags.isOff(block.getLocation(), PlotFlag.EXPLOSIONS));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> flags.isOff(block.getLocation(), PlotFlag.EXPLOSIONS));
    }

    private static PlotFlag spreadFlagOf(Block source) {
        Material type = source.getType();
        if (type == Material.FIRE || type == Material.SOUL_FIRE) {
            return PlotFlag.FIRE_SPREAD;
        }
        if (type == Material.VINE || Tag.CAVE_VINES.isTagged(type)) {
            return PlotFlag.VINE_GROW;
        }
        if (type == Material.GRASS_BLOCK || type == Material.MYCELIUM) {
            return PlotFlag.GRASS_GROW;
        }
        return PlotFlag.CROP_GROW;
    }
}
