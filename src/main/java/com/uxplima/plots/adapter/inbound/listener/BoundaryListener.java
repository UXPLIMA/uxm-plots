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

    /** A piston pulling, which reaches into whatever it is pulling from. */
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

    /**
     * Which switch a piston answers to.
     *
     * <p>A sticky piston is its own switch because it is the half that takes: an ordinary one pushes a
     * block into the plot next door and a sticky one pulls one out of it, and a redstone world that wants
     * the first does not necessarily want the second.
     */
    private boolean allowedToMove(Block piston) {
        return piston.getType() == Material.STICKY_PISTON
                ? settings.get().stickyPistons()
                : settings.get().pistons();
    }

    /**
     * A dispenser or a dropper putting something on the other side of the line.
     *
     * <p>Two blocks and two switches, because they are two things an operator thinks about separately: a
     * dispenser places water, lava and fire, and a dropper puts an item on the floor.
     *
     * <p>The target is the block it faces, which is where whatever it holds lands.
     */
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

    /**
     * A door or a trapdoor on a plot's edge, opened by somebody who is not on that plot.
     *
     * <p>A door in a wall is a hole in the wall that closes behind whoever walked through it, and it is
     * the one hole this plugin's other layers can be configured to leave open: an operator who lets
     * everybody interact on a road has let everybody through every door standing on one.
     *
     * <p>Only the edge. A door in the middle of somebody's build is that build's business and is already
     * whoever may build there's to open.
     */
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

    /**
     * An arrow fired from outside setting off a button, a target or a bell inside, or striking what lives there.
     *
     * <p>Compared against where the projectile started rather than against who fired it, because the rule
     * here is not about permission: a change may not leave the plot it started in, and an arrow is a
     * change that travels. A projectile whose origin the server has forgotten is left alone.
     *
     * <p>An entity counts as much as a block. This read only a block that was hit, so an arrow from the road
     * into a plot's animals, villagers or armour stands went through, and a stranger outside the wall could
     * kill what the owner kept. A player is the exception, because whether one player may hit another is the
     * pvp flag's answer at the victim's feet and not a boundary's.
     */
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

    /** Where a projectile landed that this layer answers for: a block, or an entity that is not a player. */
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

    /**
     * Anything that moves by teleporting, stepping across the line.
     *
     * <p>An enderman is the one everybody meets: it picks a block up on one plot and puts it down on the
     * next. A shulker and a chorus fruit do the same thing more slowly.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityTeleport(EntityTeleportEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (settings.get().entityTeleport() && to != null && boundaries.crosses(from, to)) {
            event.setCancelled(true);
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
     * Sand and gravel landing on the other side of a line from where they started to fall.
     *
     * <p>Asked of where the block started and where it lands. A falling block that drifted over a wall, or was
     * launched over one by an explosion, is the case this stops, and only its start can tell: where it stands
     * as it lands is the block it lands on.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (!settings.get().fallingBlocks()) {
            return;
        }
        // Where it started, not where it is. It was compared with where it stood when it landed, which is the
        // block it landed on: one place, so sand launched from next door came down inside and was never stopped.
        // A block whose start the server has forgotten is left alone, as a projectile's is.
        if (!(event.getEntity() instanceof org.bukkit.entity.FallingBlock falling)) {
            return;
        }
        Location started = falling.getOrigin();
        if (started != null && boundaries.crosses(started, event.getBlock().getLocation())) {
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
