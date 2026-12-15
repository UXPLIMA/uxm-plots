package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;
import java.util.function.Supplier;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.TrapDoor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.event.world.StructureGrowEvent;

import com.uxplima.plots.adapter.inbound.PlotBoundaries;
import com.uxplima.plots.adapter.outbound.PluginSettings;

public final class BoundaryListener implements Listener {

    private final PlotBoundaries boundaries;
    private final Supplier<PluginSettings.CrossBoundary> settings;

    public BoundaryListener(PlotBoundaries boundaries, Supplier<PluginSettings.CrossBoundary> settings) {
        this.boundaries = Objects.requireNonNull(boundaries, "boundaries");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (!allowedToMove(event.getBlock())) {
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

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (!allowedToMove(event.getBlock())) {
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

    private boolean allowedToMove(Block piston) {
        return piston.getType() == Material.STICKY_PISTON
                ? settings.get().stickyPistons()
                : settings.get().pistons();
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent event) {
        Block from = event.getBlock();
        boolean guarded = from.getType() == Material.DROPPER
                ? settings.get().droppers()
                : settings.get().dispensers();
        if (!guarded || !(from.getBlockData() instanceof Directional facing)) {
            return;
        }
        if (boundaries.crosses(from, from.getRelative(facing.getFacing()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDoor(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (!settings.get().doors() || event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null) {
            return;
        }
        if (!(block.getBlockData() instanceof Door) && !(block.getBlockData() instanceof TrapDoor)) {
            return;
        }
        Location standing = event.getPlayer().getLocation();
        if (standing != null
                && boundaries.onThePlotEdge(block.getLocation())
                && boundaries.crosses(standing, block.getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        Location from = event.getEntity().getOrigin();
        Location target = targetOf(event);
        if (!settings.get().projectiles() || target == null || from == null) {
            return;
        }
        if (boundaries.crosses(from, target)) {
            event.setCancelled(true);
        }
    }

    private static @org.jspecify.annotations.Nullable Location targetOf(ProjectileHitEvent event) {
        Block block = event.getHitBlock();
        if (block != null) {
            return block.getLocation();
        }
        org.bukkit.entity.Entity struck = event.getHitEntity();
        if (struck == null || struck instanceof org.bukkit.entity.Player) {
            return null;
        }
        return struck.getLocation();
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityTeleport(EntityTeleportEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (settings.get().entityTeleport() && to != null && boundaries.crosses(from, to)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        if (settings.get().liquids() && boundaries.crosses(event.getBlock(), event.getToBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent event) {
        if (settings.get().fire() && boundaries.crosses(event.getSource(), event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        Block source = event.getIgnitingBlock();
        if (settings.get().fire() && source != null && boundaries.crosses(source, event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (settings.get().explosions()) {
            event.blockList().removeIf(block -> boundaries.crosses(event.getLocation(), block.getLocation()));
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (settings.get().explosions()) {
            Block source = event.getBlock();
            event.blockList().removeIf(block -> boundaries.crosses(source, block));
        }
    }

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

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (!settings.get().fallingBlocks()) {
            return;
        }
        if (!(event.getEntity() instanceof org.bukkit.entity.FallingBlock falling)) {
            return;
        }
        Location started = falling.getOrigin();
        if (started != null && boundaries.crosses(started, event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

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
