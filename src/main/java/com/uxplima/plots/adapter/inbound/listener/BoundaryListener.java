package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;
import java.util.function.Supplier;

import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.event.world.StructureGrowEvent;

import com.uxplima.plots.adapter.inbound.PlotBoundaries;
import com.uxplima.plots.adapter.outbound.PluginSettings;

/**
 * The layer that refuses what reaches across a boundary.
 *
 * <p>None of these has a player behind it to ask about, so none of them is a permission question. The rule
 * is simpler and stricter: a change may not leave the plot it started in. A piston in one plot may not push
 * a block into the next, a liquid may not flow over the wall, and an explosion may not take blocks out of a
 * plot it did not start in.
 *
 * <p>This is the layer every product in this market adds late, after somebody has already used one of these
 * to get into a build they did not own. Each one switches off on its own, because a redstone world may want
 * pistons across the line and knows what it is asking for.
 *
 * <p>Every handler runs on the region that owns the block, which is where these events arrive, and asks
 * nothing but arithmetic and a map.
 */
public final class BoundaryListener implements Listener {

    private final PlotBoundaries boundaries;
    private final Supplier<PluginSettings.CrossBoundary> settings;

    public BoundaryListener(PlotBoundaries boundaries, Supplier<PluginSettings.CrossBoundary> settings) {
        this.boundaries = Objects.requireNonNull(boundaries, "boundaries");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /**
     * A piston pushing.
     *
     * <p>Every block it moves is checked against the piston's own plot, and the block in front of the last
     * one is checked too: a push moves the whole column one step, so the far end lands one block beyond
     * where the last block is now.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (!settings.get().pistons()) {
            return;
        }
        Block piston = event.getBlock();
        for (Block moved : event.getBlocks()) {
            if (boundaries.crosses(piston, moved)
                    || boundaries.crosses(piston, moved.getRelative(event.getDirection()))) {
                event.setCancelled(true);
                return;
            }
        }
    }

    /** A piston pulling, which reaches into whatever it is pulling from. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (!settings.get().pistons()) {
            return;
        }
        Block piston = event.getBlock();
        for (Block moved : event.getBlocks()) {
            if (boundaries.crosses(piston, moved)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    /** Water and lava going over the wall. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        if (settings.get().liquids() && boundaries.crosses(event.getBlock(), event.getToBlock())) {
            event.setCancelled(true);
        }
    }

    /** Fire spreading past the boundary, and the same for anything else that spreads block by block. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent event) {
        if (settings.get().fire() && boundaries.crosses(event.getSource(), event.getBlock())) {
            event.setCancelled(true);
        }
    }

    /** Fire started by something that is not a player, which is the other half of the same rule. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        Block source = event.getIgnitingBlock();
        if (settings.get().fire() && source != null && boundaries.crosses(source, event.getBlock())) {
            event.setCancelled(true);
        }
    }

    /**
     * An explosion, which is not cancelled but trimmed.
     *
     * <p>Cancelling it would stop the explosion the owner set off on their own plot. Taking the blocks that
     * are not theirs out of its list lets it go off and lets it stop at the wall, which is what a wall is
     * for.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (settings.get().explosions()) {
            event.blockList().removeIf(block -> boundaries.crosses(event.getLocation(), block.getLocation()));
        }
    }

    /** The same for an explosion a block set off, such as a bed in the wrong dimension. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (settings.get().explosions()) {
            Block source = event.getBlock();
            event.blockList().removeIf(block -> boundaries.crosses(source, block));
        }
    }

    /** A tree planted on one plot growing into the next. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onGrow(StructureGrowEvent event) {
        if (!settings.get().treeGrowth()) {
            return;
        }
        for (org.bukkit.block.BlockState grown : event.getBlocks()) {
            if (boundaries.crosses(event.getLocation(), grown.getLocation())) {
                event.setCancelled(true);
                return;
            }
        }
    }

    /**
     * Sand and gravel landing on the other side, and anything else an entity turns into a block.
     *
     * <p>The entity's own position is where it is about to land, so the question is asked against the block
     * it is changing rather than against where it was dropped from: a falling block that drifted over a
     * wall while it fell is the case this stops.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (!settings.get().fallingBlocks()) {
            return;
        }
        if (event.getEntity() instanceof org.bukkit.entity.FallingBlock
                && boundaries.crosses(
                        event.getEntity().getLocation(), event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    /** A portal forming across the line. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPortal(PortalCreateEvent event) {
        if (!settings.get().portals() || event.getBlocks().isEmpty()) {
            return;
        }
        org.bukkit.block.BlockState first = event.getBlocks().get(0);
        for (org.bukkit.block.BlockState block : event.getBlocks()) {
            if (boundaries.crosses(first.getLocation(), block.getLocation())) {
                event.setCancelled(true);
                return;
            }
        }
    }
}
