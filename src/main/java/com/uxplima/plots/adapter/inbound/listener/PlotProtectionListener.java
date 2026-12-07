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
 * <p>The brief calls it the obvious layer and writes it as one sentence with eleven verbs in it. Four of
 * them were missing for months and each looked covered: a boat and an item on the floor had a flag and no
 * grade, so an owner could open them to everybody or to nobody and had no third answer; a spawn egg was
 * asked for the grade a door needs; and a pearl was asked nothing at all, which is a wall with nobody at
 * the gate. Every verb of that layer is checked here now.
 *
 * <p>The cross boundary layer is not here. A piston, a dispenser and a flowing liquid start outside the plot
 * they reach into, so they ask a different question and they live in their own listener.
 */
public final class PlotProtectionListener implements Listener {

    /**
     * The two ways a player arrives somewhere without walking there.
     *
     * <p>The brief names a pearl and a chorus fruit in the same sentence as breaking a block, and the
     * reason is that a plot's wall, its locked door and its one narrow way in are the build. A throw that
     * ignores all three is not a visit, and it is the oldest way into a room whose owner left no door.
     *
     * <p>{@code CONSUMABLE_EFFECT} and not {@code CHORUS_FRUIT}: the fruit's own cause is deprecated for
     * removal, and the server now reports everything you eat that moves you under the one name.
     */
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

    /**
     * Getting into somebody else's boat.
     *
     * <p>An interaction and not a build. A boat is a thing that is touched and given back, the way a door
     * is, and an owner who trusted a neighbour to open their doors trusted them with the boat at the
     * landing. The flag layer asks the other question, which is whether anybody at all may use one here.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onVehicleEnter(VehicleEnterEvent event) {
        if (!(event.getEntered() instanceof Player player)) {
            return;
        }
        event.setCancelled(refuse(player, event.getVehicle().getLocation(), TrustGrade.INTERACT));
    }

    /**
     * Picking something up off a plot that is not yours.
     *
     * <p>A build and not an interaction: an item on the floor of somebody's plot is their property as much
     * as the chest it came out of, and a visitor who walks a hopper line clean has emptied the plot without
     * breaking one block.
     *
     * <p><b>What you dropped yourself stays yours.</b> A visitor who fumbles a stack on a friend's plot and
     * then watches it despawn in front of them has not been protected from anything, and the plugin that
     * did it reads as broken rather than strict. The server remembers who threw an item, so this costs one
     * comparison and no memory of our own.
     *
     * <p><b>And it is refused without a word.</b> Walking over an item is not asking for it: the server tries the
     * pick up on every tick somebody stands there, so a visitor standing still on a plot being judged was told
     * nothing on it may change every two seconds, for doing nothing.
     */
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

    /**
     * Landing on a plot rather than walking onto it.
     *
     * <p>This is not the question the entry rule asks. That one is whether a player may be on the plot at
     * all, and a public plot answers yes to everybody. This one is whether they may be *inside* it, and a
     * pearl over a wall is the whole point of the wall.
     *
     * <p>The pearl is spent either way. It was thrown before the server knew where it would land, and a
     * plugin that handed it back would be handing back a free throw at every wall on the server.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (!CARRIED_OVER_WALLS.contains(event.getCause())) {
            return;
        }
        event.setCancelled(refuse(event.getPlayer(), event.getTo(), TrustGrade.BUILD));
    }

    /** Let go of what was remembered about a player who has left. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        refusals.forget(event.getPlayer().getUniqueId());
    }

    /**
     * Ask, tell them if the answer is no unless {@code say} is false, and say whether to cancel.
     *
     * <p>One place, so the telling can never be forgotten by one handler and not another. Silent only for what a
     * player does without meaning to, which is walking over an item.
     */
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

    /**
     * Whether the block is a wall its world keeps locked, and tell them so when it is.
     *
     * <p>Asked after the grade, so a stranger hears that the plot is not theirs rather than a line about a
     * wall on it. The bypass is past this too: staff repair a wall somebody else's build knocked down.
     */
    private boolean stoppedByWall(Player player, Location where) {
        if (player.hasPermission(PlotAccess.BYPASS) || !boundaries.onALockedWall(where)) {
            return false;
        }
        refusals.sayWallIsLocked(player);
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

    /**
     * Which grade a right click on a block needs.
     *
     * <p>Three answers and not two. A chest is a container. <b>A spawn egg is a build:</b> it leaves a
     * living thing standing on the plot after the click is over, and somebody trusted to open a door was
     * not thereby trusted to fill the plot with cows. Everything else is an interaction.
     */
    private static TrustGrade gradeFor(@Nullable ItemStack held, Block block) {
        if (isSpawnEgg(held)) {
            return TrustGrade.BUILD;
        }
        return holdsItems(block) ? TrustGrade.CONTAINER : TrustGrade.INTERACT;
    }

    /**
     * Whether what is in hand is a spawn egg.
     *
     * <p>Read off the name because the server publishes no list of them. Every mob that exists has one,
     * each version adds mobs, and a list written here would be short on the day that version landed.
     */
    private static boolean isSpawnEgg(@Nullable ItemStack held) {
        return held != null && held.getType().name().endsWith("_SPAWN_EGG");
    }

    /** Whether this block keeps items, which is what makes opening it a container question. */
    private static boolean holdsItems(Block block) {
        return block.getState() instanceof InventoryHolder;
    }
}
