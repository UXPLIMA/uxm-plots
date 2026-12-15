package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;

import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.domain.PlotFlag;
import org.jspecify.annotations.Nullable;

public final class PlayerFlagListener implements Listener {

    private final PlotFlagLookup flags;

    public PlayerFlagListener(PlotFlagLookup flags) {
        this.flags = Objects.requireNonNull(flags, "flags");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTakeOff(org.bukkit.event.player.PlayerToggleFlightEvent event) {
        if (!event.isFlying()) {
            return;
        }
        Player player = event.getPlayer();
        if (mayFly(player)) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFlyIn(org.bukkit.event.player.PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!player.isFlying() || !event.hasChangedBlock()) {
            return;
        }
        if (mayFly(player)) {
            return;
        }
        player.setFlying(false);
        player.setAllowFlight(false);
    }

    private boolean mayFly(Player player) {
        org.bukkit.Location standing = player.getLocation();
        return standing == null
                || player.hasPermission(com.uxplima.plots.adapter.inbound.PlotAccess.BYPASS)
                || player.getGameMode() == org.bukkit.GameMode.CREATIVE
                || player.getGameMode() == org.bukkit.GameMode.SPECTATOR
                || !flags.isOff(standing, PlotFlag.FLY);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        Entity hurt = event.getEntity();
        @Nullable Entity attacker = attackerOf(event.getDamager());
        if (attacker == null) {
            return;
        }
        PlotFlag needed;
        if (attacker instanceof Player && hurt instanceof Player) {
            needed = PlotFlag.PVP;
        } else if (attacker instanceof Player) {
            needed = PlotFlag.PVE;
        } else if (hurt instanceof Player && attacker instanceof Monster) {
            needed = PlotFlag.HOSTILE_DAMAGE;
        } else {
            return;
        }
        if (flags.isOff(hurt.getLocation(), needed)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onFall(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL || !(event.getEntity() instanceof Player)) {
            return;
        }
        if (flags.isOff(event.getEntity().getLocation(), PlotFlag.FALL_DAMAGE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        boolean gettingHungrier = event.getFoodLevel() < event.getEntity().getFoodLevel();
        if (gettingHungrier && flags.isOff(event.getEntity().getLocation(), PlotFlag.HUNGER)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (flags.isOff(event.getItemDrop().getLocation(), PlotFlag.ITEM_DROP)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPickUp(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player && flags.isOff(event.getItem().getLocation(), PlotFlag.ITEM_PICKUP)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onVehicle(VehicleEnterEvent event) {
        if (event.getEntered() instanceof Player
                && flags.isOff(event.getVehicle().getLocation(), PlotFlag.VEHICLE_USE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onUseEntity(PlayerInteractEntityEvent event) {
        Entity clicked = event.getRightClicked();
        if (clicked instanceof ItemFrame && flags.isOff(clicked.getLocation(), PlotFlag.ITEM_FRAME_USE)) {
            event.setCancelled(true);
            return;
        }
        if (clicked instanceof ArmorStand && flags.isOff(clicked.getLocation(), PlotFlag.ARMOUR_STAND_USE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onArmourStand(PlayerArmorStandManipulateEvent event) {
        if (flags.isOff(event.getRightClicked().getLocation(), PlotFlag.ARMOUR_STAND_USE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHitFrame(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof ItemFrame
                && attackerOf(event.getDamager()) instanceof Player
                && flags.isOff(event.getEntity().getLocation(), PlotFlag.ITEM_FRAME_USE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        if (flags.isOff(event.getFrom(), PlotFlag.PORTAL_USE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        @Nullable Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        if (event.getAction() == Action.PHYSICAL) {
            if (isPlate(block.getType()) && flags.isOff(block.getLocation(), PlotFlag.PRESSURE_PLATE)) {
                event.setCancelled(true);
            }
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        @Nullable PlotFlag needed = switchFlagOf(block.getType());
        if (needed != null && flags.isOff(block.getLocation(), needed)) {
            event.setCancelled(true);
        }
    }

    private static @Nullable Entity attackerOf(Entity damager) {
        if (damager instanceof Projectile shot) {
            return shot.getShooter() instanceof Entity shooter ? shooter : null;
        }
        return damager;
    }

    private static boolean isPlate(Material type) {
        return Tag.PRESSURE_PLATES.isTagged(type);
    }

    private static @Nullable PlotFlag switchFlagOf(Material type) {
        if (Tag.DOORS.isTagged(type) || Tag.TRAPDOORS.isTagged(type) || Tag.FENCE_GATES.isTagged(type)) {
            return PlotFlag.DOOR;
        }
        if (Tag.BUTTONS.isTagged(type)) {
            return PlotFlag.BUTTONS;
        }
        if (type == Material.LEVER) {
            return PlotFlag.LEVER;
        }
        return null;
    }
}
