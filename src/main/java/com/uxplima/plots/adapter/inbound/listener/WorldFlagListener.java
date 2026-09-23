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

/**
 * The flags that are about the world rather than about a player.
 *
 * <p>None of these asks who did it, because nobody did: a crop grows, ice forms, fire spreads and a mob
 * appears. Each one is a switch an owner threw on their own plot, and the answer is the same whoever is
 * standing there.
 *
 * <p>Every handler is {@code ignoreCancelled} and runs at {@code LOW}, so it refuses before anything else
 * spends work on the event and says nothing about one another plugin has already stopped.
 *
 * <p>Nothing here sends a message. A flag is not a refusal: an owner who turned crops off is not being
 * told they may not farm, they decided crops do not grow here, and a line about it every time a wheat
 * block ticks would be unreadable.
 */
public final class WorldFlagListener implements Listener {

    private final PlotFlagLookup flags;
    private final PlotLocations where;
    private final RedstoneLimiter redstone;

    public WorldFlagListener(PlotFlagLookup flags, PlotLocations where, RedstoneLimiter redstone) {
        this.flags = Objects.requireNonNull(flags, "flags");
        this.where = Objects.requireNonNull(where, "where");
        this.redstone = Objects.requireNonNull(redstone, "redstone");
    }

    /**
     * Redstone, which two things can stop: the owner's switch and the rate.
     *
     * <p>A redstone event cannot be cancelled. It is told what the new current is, so the way to switch
     * redstone off is to answer that nothing changed.
     */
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

    /**
     * A piston moving, counted with the plot's redstone.
     *
     * <p>Requirement nineteen switches off the plot whose redstone runs away, and it counted only current
     * changing on a wire. A piston clock or a flying machine is the classic lag machine and moves blocks far
     * more often than it changes current, so the plot doing it was never counted and never paused.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPistonOut(org.bukkit.event.block.BlockPistonExtendEvent event) {
        if (paused(event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    /** A piston pulling back, counted the same way. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPistonIn(org.bukkit.event.block.BlockPistonRetractEvent event) {
        if (paused(event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    /** Count one moving part against the plot it is in, and say whether that plot is switched off. */
    private boolean paused(Location at) {
        return countedAs(at).map(plot -> !redstone.allow(plot)).orElse(false);
    }

    /**
     * The plot a moving part counts against, which is the whole build when its square is one of several.
     *
     * <p>Counted by square, a merged build had one allowance per square it covered: a clock spread over four
     * squares ran four times the rate a single plot is allowed, and a pause on one square left the other
     * three running. A square nobody owns is still counted on its own, as it always was.
     */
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

    /**
     * Anything that spreads from one block to the next: fire, grass, vines and mushrooms.
     *
     * <p>The source decides which flag is asked for, because the three of them are different switches and
     * an owner who turned fire off did not thereby stop their grass growing.
     */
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

    /** Ice and snow settling, which are two switches wearing one event. */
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
            // A mob a player asked for is a player's business and is answered by the trust check, not by
            // the switch that says whether mobs appear on their own.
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

    /**
     * An explosion, trimmed rather than cancelled.
     *
     * <p>The flag is read per block rather than once for the whole blast, because a blast reaches across
     * plots and each of them has its own answer. An owner who turned explosions off keeps their blocks
     * whoever set the charge off next door.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> flags.isOff(block.getLocation(), PlotFlag.EXPLOSIONS));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> flags.isOff(block.getLocation(), PlotFlag.EXPLOSIONS));
    }

    /** Which switch a spreading block belongs to. */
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
