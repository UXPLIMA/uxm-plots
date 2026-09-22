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

/**
 * The flags that are about a player: fighting, falling, going hungry, dropping and coming in.
 *
 * <p>These are separate from the world's own flags because they need the player rather than the block, and
 * because the question a few of them ask is about the attacker's victim rather than about where the
 * attacker is standing. A bow fired from a road into a plot is decided by the plot, which is where the
 * arrow lands and where the player who was hit is standing.
 *
 * <p>Nothing here says anything either. A flag is not a refusal, and a line every time a player falls on a
 * plot where fall damage is off would be worse than the damage.
 */
public final class PlayerFlagListener implements Listener {

    private final PlotFlagLookup flags;

    public PlayerFlagListener(PlotFlagLookup flags) {
        this.flags = Objects.requireNonNull(flags, "flags");
    }

    /**
     * One entity hurting another.
     *
     * <p>Three switches meet here and the pair decides which one is asked: a player hitting a player is
     * pvp, a player hitting anything else is pve, and anything hostile hitting a player is hostile damage.
     * A projectile is read back to whoever fired it, because an arrow is its shooter's hand at a distance.
     */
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

    /**
     * An item frame or an armour stand, used by somebody who is not its owner's crew.
     *
     * <p>These are flags rather than trust, so an owner who turns one off has turned it off for
     * everybody including themselves. A museum whose frames nobody may empty is the ordinary reason, and
     * an owner who wants their own back turns it on again.
     *
     * <p>The armour stand has its own event as well, because taking the helmet off one is not a
     * right click on it: the server tells a plugin about the manipulation and not about the click.
     */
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

    /** Taking something off an armour stand, or putting something on it. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onArmourStand(PlayerArmorStandManipulateEvent event) {
        if (flags.isOff(event.getRightClicked().getLocation(), PlotFlag.ARMOUR_STAND_USE)) {
            event.setCancelled(true);
        }
    }

    /**
     * Emptying an item frame by hitting it.
     *
     * <p>The other half of the frame flag and the half everybody forgets: a frame is emptied by punching
     * it, not by clicking it, so a plugin that guards only the click guards nothing at all.
     */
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

    /**
     * The switches that live on a block a player is touching: doors, levers, buttons and plates.
     *
     * <p>These are flags rather than trust, so they refuse the owner as well. An owner who turned their
     * own doors off meant exactly that, usually because a build is a museum and they are tired of visitors
     * opening it.
     */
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

    /** Whoever is really behind a hit: the shooter of an arrow, or the entity itself. */
    private static @Nullable Entity attackerOf(Entity damager) {
        if (damager instanceof Projectile shot) {
            return shot.getShooter() instanceof Entity shooter ? shooter : null;
        }
        return damager;
    }

    private static boolean isPlate(Material type) {
        return Tag.PRESSURE_PLATES.isTagged(type);
    }

    /** Which switch a block a player right clicked belongs to, or null when it belongs to none. */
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
