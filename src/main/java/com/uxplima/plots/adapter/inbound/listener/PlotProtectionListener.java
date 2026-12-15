package com.uxplima.plots.adapter.inbound.listener;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import com.uxplima.plots.adapter.inbound.PlotAccess;
import com.uxplima.plots.adapter.inbound.PlotBoundaries;
import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.adapter.inbound.Refusals;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.TrustGrade;
import org.jspecify.annotations.Nullable;

public final class PlotProtectionListener implements Listener {

    private static final Set<TeleportCause> CARRIED_OVER_WALLS =
            EnumSet.of(TeleportCause.ENDER_PEARL, TeleportCause.CONSUMABLE_EFFECT);

    private final PlotAccess access;
    private final Refusals refusals;
    private final PlotFlagLookup flags;
    private final PlotBoundaries boundaries;

    public PlotProtectionListener(
            PlotAccess access, Refusals refusals, PlotFlagLookup flags, PlotBoundaries boundaries) {
        this.access = Objects.requireNonNull(access, "access");
        this.refusals = Objects.requireNonNull(refusals, "refusals");
        this.flags = Objects.requireNonNull(flags, "flags");
        this.boundaries = Objects.requireNonNull(boundaries, "boundaries");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Location where = event.getBlock().getLocation();
        if (refuse(event.getPlayer(), where, TrustGrade.BUILD)
                || stoppedByWall(event.getPlayer(), where)
                || stoppedByFlag(event.getPlayer(), where, PlotFlag.BREAK)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Location where = event.getBlockPlaced().getLocation();
        if (refuse(event.getPlayer(), where, TrustGrade.BUILD)
                || stoppedByWall(event.getPlayer(), where)
                || stoppedByFlag(event.getPlayer(), where, PlotFlag.PLACE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.PHYSICAL) {
            return;
        }
        @Nullable Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        TrustGrade needed = gradeFor(event.getItem(), block);
        if (refuse(event.getPlayer(), block.getLocation(), needed)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        Entity clicked = event.getRightClicked();
        TrustGrade needed = clicked instanceof InventoryHolder ? TrustGrade.CONTAINER : TrustGrade.INTERACT;
        event.setCancelled(refuse(event.getPlayer(), clicked.getLocation(), needed));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onArmourStand(PlayerArmorStandManipulateEvent event) {
        event.setCancelled(refuse(event.getPlayer(), event.getRightClicked().getLocation(), TrustGrade.CONTAINER));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        Location where = event.getBlock().getLocation();
        event.setCancelled(
                refuse(event.getPlayer(), where, TrustGrade.BUILD) || stoppedByWall(event.getPlayer(), where));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        event.setCancelled(refuse(event.getPlayer(), event.getBlock().getLocation(), TrustGrade.BUILD));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent event) {
        @Nullable Player player = event.getPlayer();
        if (player == null) {
            return;
        }
        event.setCancelled(refuse(player, event.getEntity().getLocation(), TrustGrade.BUILD));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent event) {
        if (!(event.getRemover() instanceof Player player)) {
            return;
        }
        event.setCancelled(refuse(player, event.getEntity().getLocation(), TrustGrade.BUILD));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamageEntity(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) {
            return;
        }
        Entity hit = event.getEntity();
        if (hit instanceof Player) {
            return;
        }
        event.setCancelled(refuse(player, hit.getLocation(), TrustGrade.BUILD));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onVehicleEnter(VehicleEnterEvent event) {
        if (!(event.getEntered() instanceof Player player)) {
            return;
        }
        event.setCancelled(refuse(player, event.getVehicle().getLocation(), TrustGrade.INTERACT));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPickUp(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Item item = event.getItem();
        if (player.getUniqueId().equals(item.getThrower())) {
            return;
        }
        event.setCancelled(refuse(player, item.getLocation(), TrustGrade.BUILD, false));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (!CARRIED_OVER_WALLS.contains(event.getCause())) {
            return;
        }
        event.setCancelled(refuse(event.getPlayer(), event.getTo(), TrustGrade.BUILD));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        refusals.forget(event.getPlayer().getUniqueId());
    }

    private boolean refuse(Player player, Location where, TrustGrade grade, boolean say) {
        PlotAccess.Decision decision = access.decide(player, where, grade);
        if (decision.allowed()) {
            return false;
        }
        if (say) {
            refusals.say(player, decision);
        }
        return true;
    }

    private boolean refuse(Player player, Location where, TrustGrade grade) {
        return refuse(player, where, grade, true);
    }

    private boolean stoppedByWall(Player player, Location where) {
        if (player.hasPermission(PlotAccess.BYPASS) || !boundaries.onALockedWall(where)) {
            return false;
        }
        refusals.sayWallIsLocked(player);
        return true;
    }

    private boolean stoppedByFlag(Player player, Location where, PlotFlag flag) {
        if (player.hasPermission(PlotAccess.BYPASS) || flags.isOn(where, flag)) {
            return false;
        }
        refusals.sayFlagOff(player, flag);
        return true;
    }

    private static TrustGrade gradeFor(@Nullable ItemStack held, Block block) {
        if (isSpawnEgg(held)) {
            return TrustGrade.BUILD;
        }
        return holdsItems(block) ? TrustGrade.CONTAINER : TrustGrade.INTERACT;
    }

    private static boolean isSpawnEgg(@Nullable ItemStack held) {
        return held != null && held.getType().name().endsWith("_SPAWN_EGG");
    }

    private static boolean holdsItems(Block block) {
        return block.getState() instanceof InventoryHolder;
    }
}
