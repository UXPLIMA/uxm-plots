package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.InventoryHolder;

import com.uxplima.plots.adapter.inbound.PlotAccess;
import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.adapter.inbound.Refusals;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.TrustGrade;
import org.jspecify.annotations.Nullable;

/**
 * The layer that refuses the obvious: building, breaking, opening and touching on a plot that is not yours.
 *
 * <p>Every one of these events asks {@link PlotAccess} the same question and differs only in which grade
 * its action needs. That is the whole design: a protection written once per event is a protection with a
 * different rule in each of them, and the one that is wrong is the one nobody thought to test.
 *
 * <p>Every handler is {@code ignoreCancelled = true} and runs at {@code LOW}. Low, because a plugin that
 * refuses should refuse before anything else spends work on the event; cancelled events are skipped because
 * something else has already refused and saying so twice helps nobody.
 *
 * <p>The cross boundary layer is not here. A piston, a dispenser and a flowing liquid start outside the plot
 * they reach into, so they ask a different question and they live in their own listener.
 */
public final class PlotProtectionListener implements Listener {

    private final PlotAccess access;
    private final Refusals refusals;
    private final PlotFlagLookup flags;

    public PlotProtectionListener(PlotAccess access, Refusals refusals, PlotFlagLookup flags) {
        this.access = Objects.requireNonNull(access, "access");
        this.refusals = Objects.requireNonNull(refusals, "refusals");
        this.flags = Objects.requireNonNull(flags, "flags");
    }

    /**
     * Breaking a block: trusted first, and then the switch.
     *
     * <p>The switch refuses the owner too. An owner who turned breaking off on their own plot meant it, and
     * the line they read names the flag rather than telling them they are not trusted on their own land.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Location where = event.getBlock().getLocation();
        if (refuse(event.getPlayer(), where, TrustGrade.BUILD)
                || stoppedByFlag(event.getPlayer(), where, PlotFlag.BREAK)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Location where = event.getBlockPlaced().getLocation();
        if (refuse(event.getPlayer(), where, TrustGrade.BUILD)
                || stoppedByFlag(event.getPlayer(), where, PlotFlag.PLACE)) {
            event.setCancelled(true);
        }
    }

    /**
     * A right click on a block, which is two different questions wearing one event.
     *
     * <p>A chest is a container and a door is an interaction, and an owner who trusted somebody to open
     * their doors did not thereby trust them with their chests. The block decides which grade is asked for,
     * so the distinction costs one check rather than a second listener.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.PHYSICAL) {
            return;
        }
        @Nullable Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        TrustGrade needed = holdsItems(block) ? TrustGrade.CONTAINER : TrustGrade.INTERACT;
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
        event.setCancelled(refuse(event.getPlayer(), event.getBlock().getLocation(), TrustGrade.BUILD));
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

    /**
     * Hitting something on somebody else's plot.
     *
     * <p>A painting, an item frame and an armour stand are somebody's build rather than a mob, and breaking
     * one with a punch is the oldest way around a protection that only watches blocks. A mob is a different
     * question and belongs with the flags, so this refuses the build case and leaves the rest alone.
     */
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

    /** Let go of what was remembered about a player who has left. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        refusals.forget(event.getPlayer().getUniqueId());
    }

    /**
     * Ask, tell them if the answer is no, and say whether to cancel.
     *
     * <p>One place, so the telling can never be forgotten by one handler and not another.
     */
    private boolean refuse(Player player, Location where, TrustGrade grade) {
        PlotAccess.Decision decision = access.decide(player, where, grade);
        if (decision.allowed()) {
            return false;
        }
        refusals.say(player, decision);
        return true;
    }

    /**
     * Whether a switch stops this, and tell them so when it does.
     *
     * <p>A player who holds the bypass is past this as well: a member of staff repairing a build cannot be
     * stopped by the switch the owner threw, or the repair needs the owner to be online.
     */
    private boolean stoppedByFlag(Player player, Location where, PlotFlag flag) {
        if (player.hasPermission(PlotAccess.BYPASS) || flags.isOn(where, flag)) {
            return false;
        }
        refusals.sayFlagOff(player, flag);
        return true;
    }

    /** Whether this block keeps items, which is what makes opening it a container question. */
    private static boolean holdsItems(Block block) {
        return block.getState() instanceof InventoryHolder;
    }
}
