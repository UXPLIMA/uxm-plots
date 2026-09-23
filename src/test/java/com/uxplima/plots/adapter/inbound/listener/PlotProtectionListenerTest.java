package com.uxplima.plots.adapter.inbound.listener;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.minecart.StorageMinecart;
import org.bukkit.event.Cancellable;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;

import com.uxplima.plots.adapter.inbound.PlotAccess;
import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.adapter.inbound.Refusals;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.TrustGrade;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * Each thing a player does on a plot asks for the grade it needs, and is refused without it.
 *
 * <p>The rule itself is {@link PlotAccess}, tested on its own. What is left here is the part only this listener
 * knows: which of the four grades each action is. The visitor below holds interact and nothing else, so an action
 * that asks the wrong grade shows up at once: a chest opened on interact is a chest a visitor empties, and a spawn
 * egg used on interact is a visitor filling a build with mobs.
 */
final class PlotProtectionListenerTest {

    private static final Location HERE = new Location(null, 3.5d, 64.0d, 3.5d);

    private final PlotAccess access = Mockito.mock(PlotAccess.class);
    private final Refusals refusals = Mockito.mock(Refusals.class);
    private final PlotFlagLookup flags = Mockito.mock(PlotFlagLookup.class);
    private final UUID visitorId = UUID.randomUUID();
    private final Player visitor = Mockito.mock(Player.class);
    private final Set<TrustGrade> held = EnumSet.of(TrustGrade.INTERACT);

    private PlotProtectionListener listener;

    @BeforeEach
    void setUp() {
        Mockito.when(visitor.getUniqueId()).thenReturn(visitorId);
        Mockito.when(access.decide(Mockito.any(), Mockito.any(), Mockito.any()))
                .thenAnswer(asked -> decision(held.contains(asked.<TrustGrade>getArgument(2))));
        Mockito.when(flags.isOn(Mockito.any(Location.class), Mockito.any())).thenReturn(true);
        listener = new PlotProtectionListener(access, refusals, flags);
    }

    @Test
    @DisplayName("breaking, placing and emptying a bucket need build")
    void buildingNeedsBuild() {
        Block stone = block(Material.STONE, null);
        Block air = block(Material.AIR, null);
        BlockBreakEvent broken = event(BlockBreakEvent.class);
        Mockito.when(broken.getBlock()).thenReturn(stone);
        BlockPlaceEvent placed = event(BlockPlaceEvent.class);
        Mockito.when(placed.getBlockPlaced()).thenReturn(stone);
        PlayerBucketEmptyEvent bucket = event(PlayerBucketEmptyEvent.class);
        Mockito.when(bucket.getBlock()).thenReturn(air);

        listener.onBreak(broken);
        listener.onPlace(placed);
        listener.onBucketEmpty(bucket);

        Mockito.verify(broken).setCancelled(true);
        Mockito.verify(placed).setCancelled(true);
        Mockito.verify(bucket).setCancelled(true);
        Mockito.verify(refusals, Mockito.atLeastOnce()).say(Mockito.eq(visitor), Mockito.any());
    }

    @Test
    @DisplayName("a lever needs interact, a chest needs container, and a spawn egg on anything needs build")
    void clickingABlock() {
        PlayerInteractEvent lever = click(block(Material.LEVER, null), null);
        Chest chestState = Mockito.mock(Chest.class);
        PlayerInteractEvent chest = click(block(Material.CHEST, chestState), null);
        ItemStack cowEgg = Mockito.mock(ItemStack.class);
        Mockito.when(cowEgg.getType()).thenReturn(Material.COW_SPAWN_EGG);
        PlayerInteractEvent egg = click(block(Material.LEVER, null), cowEgg);

        listener.onInteract(lever);
        listener.onInteract(chest);
        listener.onInteract(egg);

        Mockito.verify(lever, Mockito.never()).setCancelled(true);
        Mockito.verify(chest).setCancelled(true);
        Mockito.verify(egg).setCancelled(true);
    }

    @Test
    @DisplayName("a cow needs interact, a storage minecart and an armour stand need container")
    void clickingAnEntity() {
        PlayerInteractEntityEvent cow = entityClick(Mockito.mock(Cow.class));
        PlayerInteractEntityEvent cart = entityClick(Mockito.mock(StorageMinecart.class));
        PlayerArmorStandManipulateEvent stand = event(PlayerArmorStandManipulateEvent.class);
        ArmorStand armourStand = Mockito.mock(ArmorStand.class);
        Mockito.when(armourStand.getLocation()).thenReturn(HERE);
        Mockito.when(stand.getRightClicked()).thenReturn(armourStand);

        listener.onInteractEntity(cow);
        listener.onInteractEntity(cart);
        listener.onArmourStand(stand);

        Mockito.verify(cow).setCancelled(false);
        Mockito.verify(cart).setCancelled(true);
        Mockito.verify(stand).setCancelled(true);
    }

    @Test
    @DisplayName("hurting an animal needs build, and hurting a player is not this layer's question")
    void hurting() {
        EntityDamageByEntityEvent onCow = hurt(Mockito.mock(Cow.class));
        EntityDamageByEntityEvent onPlayer = hurt(Mockito.mock(Player.class));

        listener.onDamageEntity(onCow);
        listener.onDamageEntity(onPlayer);

        Mockito.verify(onCow).setCancelled(true);
        Mockito.verify(onPlayer, Mockito.never()).setCancelled(Mockito.anyBoolean());
    }

    @Test
    @DisplayName("picking up somebody else's item needs build, and picking up your own never asks")
    void pickingUp() {
        EntityPickupItemEvent theirs = pickUp(UUID.randomUUID());
        EntityPickupItemEvent own = pickUp(visitorId);

        listener.onPickUp(theirs);
        listener.onPickUp(own);

        Mockito.verify(theirs).setCancelled(true);
        Mockito.verify(own, Mockito.never()).setCancelled(Mockito.anyBoolean());
        Mockito.verify(
                        refusals,
                        Mockito.never()
                                .description("walking over an item is tried every tick, so a refusal said here is said"
                                        + " every two seconds to somebody standing still"))
                .say(Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("an ender pearl over the wall needs build, and a command teleport is not asked")
    void pearls() {
        PlayerTeleportEvent pearl = teleport(PlayerTeleportEvent.TeleportCause.ENDER_PEARL);
        PlayerTeleportEvent command = teleport(PlayerTeleportEvent.TeleportCause.COMMAND);

        listener.onTeleport(pearl);
        listener.onTeleport(command);

        Mockito.verify(pearl).setCancelled(true);
        Mockito.verify(command, Mockito.never()).setCancelled(Mockito.anyBoolean());
    }

    @Test
    @DisplayName("a builder is still stopped by a break flag the owner turned off, and staff are not")
    void flagsOnTopOfTrust() {
        held.add(TrustGrade.BUILD);
        Mockito.when(flags.isOn(Mockito.any(Location.class), Mockito.eq(PlotFlag.BREAK)))
                .thenReturn(false);
        Block stone = block(Material.STONE, null);
        BlockBreakEvent builder = event(BlockBreakEvent.class);
        Mockito.when(builder.getBlock()).thenReturn(stone);
        BlockBreakEvent staff = event(BlockBreakEvent.class);
        Mockito.when(staff.getBlock()).thenReturn(stone);

        listener.onBreak(builder);
        Mockito.when(visitor.hasPermission(PlotAccess.BYPASS)).thenReturn(true);
        listener.onBreak(staff);

        Mockito.verify(builder).setCancelled(true);
        Mockito.verify(refusals).sayFlagOff(visitor, PlotFlag.BREAK);
        Mockito.verify(staff, Mockito.never()).setCancelled(true);
    }

    private static PlotAccess.Decision decision(boolean allowed) {
        return new PlotAccess.Decision(
                allowed ? PlotAccess.Reason.ALLOWED : PlotAccess.Reason.NOT_TRUSTED,
                Optional.empty(),
                Optional.empty());
    }

    private <T extends Cancellable> T event(Class<T> type) {
        T event = Mockito.mock(type);
        if (event instanceof org.bukkit.event.player.PlayerEvent player) {
            Mockito.when(player.getPlayer()).thenReturn(visitor);
        }
        if (event instanceof BlockBreakEvent broken) {
            Mockito.when(broken.getPlayer()).thenReturn(visitor);
        }
        if (event instanceof BlockPlaceEvent placed) {
            Mockito.when(placed.getPlayer()).thenReturn(visitor);
        }
        return event;
    }

    private static Block block(Material type, @Nullable BlockState state) {
        BlockState drawn = state == null ? Mockito.mock(BlockState.class) : state;
        Block block = Mockito.mock(Block.class);
        Mockito.when(block.getType()).thenReturn(type);
        Mockito.when(block.getLocation()).thenReturn(HERE);
        Mockito.when(block.getState()).thenReturn(drawn);
        return block;
    }

    private PlayerInteractEvent click(Block block, @Nullable ItemStack held) {
        PlayerInteractEvent event = event(PlayerInteractEvent.class);
        Mockito.when(event.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        Mockito.when(event.getClickedBlock()).thenReturn(block);
        Mockito.when(event.getItem()).thenReturn(held);
        return event;
    }

    private PlayerInteractEntityEvent entityClick(org.bukkit.entity.Entity clicked) {
        Mockito.when(clicked.getLocation()).thenReturn(HERE);
        PlayerInteractEntityEvent event = event(PlayerInteractEntityEvent.class);
        Mockito.when(event.getRightClicked()).thenReturn(clicked);
        return event;
    }

    private EntityDamageByEntityEvent hurt(org.bukkit.entity.Entity hit) {
        Mockito.when(hit.getLocation()).thenReturn(HERE);
        EntityDamageByEntityEvent event = Mockito.mock(EntityDamageByEntityEvent.class);
        Mockito.when(event.getDamager()).thenReturn(visitor);
        Mockito.when(event.getEntity()).thenReturn(hit);
        return event;
    }

    private EntityPickupItemEvent pickUp(UUID thrower) {
        Item item = Mockito.mock(Item.class);
        Mockito.when(item.getThrower()).thenReturn(thrower);
        Mockito.when(item.getLocation()).thenReturn(HERE);
        EntityPickupItemEvent event = Mockito.mock(EntityPickupItemEvent.class);
        Mockito.when(event.getEntity()).thenReturn(visitor);
        Mockito.when(event.getItem()).thenReturn(item);
        return event;
    }

    private PlayerTeleportEvent teleport(PlayerTeleportEvent.TeleportCause cause) {
        PlayerTeleportEvent event = event(PlayerTeleportEvent.class);
        Mockito.when(event.getCause()).thenReturn(cause);
        Mockito.when(event.getTo()).thenReturn(HERE);
        return event;
    }
}
