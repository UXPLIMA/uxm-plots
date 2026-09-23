package com.uxplima.plots.adapter.inbound.listener;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;

import com.uxplima.plots.adapter.inbound.PlotAccess;
import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.Mockito;

/**
 * The flags about a player are asked where they apply, and refuse only what the owner turned off.
 *
 * <p>Two plots side by side: a museum with every one of these flags off, and a plot with all of them on. Each
 * refusal is shown in the museum and shown not to happen next door, so a listener that refused everything would
 * fail as surely as one that refused nothing. The cases that decide where a question is asked are the ones that
 * matter most: an arrow is its shooter's hand at a distance, a hit is decided where the victim stands, and a
 * player already in the air is brought down when they fly over a plot that forbids it.
 */
final class PlayerFlagListenerTest {

    private static final PlotWorldSpec SPEC = Worlds.of("creative");
    private static final Set<PlotFlag> OFF_IN_THE_MUSEUM = EnumSet.of(
            PlotFlag.PVP,
            PlotFlag.PVE,
            PlotFlag.HOSTILE_DAMAGE,
            PlotFlag.FALL_DAMAGE,
            PlotFlag.HUNGER,
            PlotFlag.ITEM_FRAME_USE,
            PlotFlag.DOOR,
            PlotFlag.LEVER,
            PlotFlag.PRESSURE_PLATE,
            PlotFlag.FLY);

    private World creative;
    private PlayerFlagListener listener;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        creative = server.addSimpleWorld("creative");
        Plot museum = Plot.claimedBy(PlotId.of("creative", 0, 0), UUID.randomUUID(), Instant.EPOCH);
        Plot open = Plot.claimedBy(PlotId.of("creative", 1, 0), UUID.randomUUID(), Instant.EPOCH);
        for (PlotFlag flag : OFF_IN_THE_MUSEUM) {
            museum = museum.withFlag(flag, Boolean.FALSE);
            open = open.withFlag(flag, Boolean.TRUE);
        }
        PlotRepository plots = Mockito.mock(PlotRepository.class);
        Mockito.when(plots.find(Mockito.any())).thenReturn(Optional.empty());
        Mockito.when(plots.find(museum.id())).thenReturn(Optional.of(museum));
        Mockito.when(plots.find(open.id())).thenReturn(Optional.of(open));
        listener =
                new PlayerFlagListener(new PlotFlagLookup(new PlotLocations(worlds()), plots, (plot, flag) -> false));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a player hitting a player, by hand or by arrow, is refused in the museum and not next door")
    void pvp() {
        Player attacker = player(nextDoor());
        EntityDamageByEntityEvent byHand = hit(player(museum()), attacker);
        EntityDamageByEntityEvent byArrow = hit(player(museum()), arrowFrom(attacker));
        EntityDamageByEntityEvent nextDoorHit = hit(player(nextDoor()), attacker);

        listener.onDamage(byHand);
        listener.onDamage(byArrow);
        listener.onDamage(nextDoorHit);

        Mockito.verify(byHand).setCancelled(true);
        Mockito.verify(byArrow).setCancelled(true);
        Mockito.verify(nextDoorHit, Mockito.never()).setCancelled(true);
    }

    @Test
    @DisplayName("a player hitting a cow is pve, a zombie hitting a player is hostile damage, and a cow is neither")
    void pveAndHostileDamage() {
        EntityDamageByEntityEvent playerOnCow = hit(entity(Cow.class, museum()), player(nextDoor()));
        EntityDamageByEntityEvent zombieOnPlayer = hit(player(museum()), entity(Zombie.class, museum()));
        EntityDamageByEntityEvent cowOnPlayer = hit(player(museum()), entity(Cow.class, museum()));

        listener.onDamage(playerOnCow);
        listener.onDamage(zombieOnPlayer);
        listener.onDamage(cowOnPlayer);

        Mockito.verify(playerOnCow).setCancelled(true);
        Mockito.verify(zombieOnPlayer).setCancelled(true);
        Mockito.verify(cowOnPlayer, Mockito.never()).setCancelled(true);
    }

    @Test
    @DisplayName("falling and going hungry are spared in the museum, and eating is never stopped")
    void fallAndHunger() {
        EntityDamageEvent fall = fall(player(museum()));
        EntityDamageEvent fallNextDoor = fall(player(nextDoor()));
        FoodLevelChangeEvent hungrier = food(player(museum()), 20, 19);
        FoodLevelChangeEvent eating = food(player(museum()), 10, 14);

        listener.onFall(fall);
        listener.onFall(fallNextDoor);
        listener.onHunger(hungrier);
        listener.onHunger(eating);

        Mockito.verify(fall).setCancelled(true);
        Mockito.verify(fallNextDoor, Mockito.never()).setCancelled(true);
        Mockito.verify(hungrier).setCancelled(true);
        Mockito.verify(eating, Mockito.never()).setCancelled(true);
    }

    @Test
    @DisplayName("a frame is guarded against the punch that empties it, not only the click")
    void aFrameIsPunched() {
        EntityDamageByEntityEvent punched = hit(entity(ItemFrame.class, museum()), player(museum()));
        EntityDamageByEntityEvent punchedNextDoor = hit(entity(ItemFrame.class, nextDoor()), player(nextDoor()));

        listener.onHitFrame(punched);
        listener.onHitFrame(punchedNextDoor);

        Mockito.verify(punched).setCancelled(true);
        Mockito.verify(punchedNextDoor, Mockito.never()).setCancelled(true);
    }

    @Test
    @DisplayName("a door, a lever and a pressure plate are each asked their own flag, and a chest none of them")
    void theSwitches() {
        PlayerInteractEvent door = touch(Material.OAK_DOOR, Action.RIGHT_CLICK_BLOCK, museum());
        PlayerInteractEvent lever = touch(Material.LEVER, Action.RIGHT_CLICK_BLOCK, museum());
        PlayerInteractEvent plate = touch(Material.STONE_PRESSURE_PLATE, Action.PHYSICAL, museum());
        PlayerInteractEvent chest = touch(Material.CHEST, Action.RIGHT_CLICK_BLOCK, museum());
        PlayerInteractEvent doorNextDoor = touch(Material.OAK_DOOR, Action.RIGHT_CLICK_BLOCK, nextDoor());

        for (PlayerInteractEvent event : List.of(door, lever, plate, chest, doorNextDoor)) {
            listener.onInteract(event);
        }

        Mockito.verify(door).setCancelled(true);
        Mockito.verify(lever).setCancelled(true);
        Mockito.verify(plate).setCancelled(true);
        Mockito.verify(chest, Mockito.never()).setCancelled(true);
        Mockito.verify(doorNextDoor, Mockito.never()).setCancelled(true);
    }

    @Test
    @DisplayName("taking off is refused in the museum, landing never is, and creative and staff are not asked")
    void takingOff() {
        Player walker = player(museum());
        Player creativeFlyer = player(museum());
        Mockito.when(creativeFlyer.getGameMode()).thenReturn(GameMode.CREATIVE);
        Player staff = player(museum());
        Mockito.when(staff.hasPermission(PlotAccess.BYPASS)).thenReturn(true);
        PlayerToggleFlightEvent up = new PlayerToggleFlightEvent(walker, true);
        PlayerToggleFlightEvent down = new PlayerToggleFlightEvent(walker, false);
        PlayerToggleFlightEvent creativeUp = new PlayerToggleFlightEvent(creativeFlyer, true);
        PlayerToggleFlightEvent staffUp = new PlayerToggleFlightEvent(staff, true);
        PlayerToggleFlightEvent upNextDoor = new PlayerToggleFlightEvent(player(nextDoor()), true);

        for (PlayerToggleFlightEvent event : List.of(up, down, creativeUp, staffUp, upNextDoor)) {
            listener.onTakeOff(event);
        }

        org.assertj.core.api.Assertions.assertThat(up.isCancelled()).isTrue();
        org.assertj.core.api.Assertions.assertThat(List.of(down, creativeUp, staffUp, upNextDoor))
                .noneMatch(PlayerToggleFlightEvent::isCancelled);
    }

    @Test
    @DisplayName("somebody who flies in over the museum from next door is brought down")
    void flyingIn() {
        Player flying = player(museum());
        Mockito.when(flying.isFlying()).thenReturn(true);
        Player flyingNextDoor = player(nextDoor());
        Mockito.when(flyingNextDoor.isFlying()).thenReturn(true);

        listener.onFlyIn(moved(flying));
        listener.onFlyIn(moved(flyingNextDoor));

        Mockito.verify(flying).setFlying(false);
        Mockito.verify(flying).setAllowFlight(false);
        Mockito.verify(flyingNextDoor, Mockito.never()).setFlying(false);
    }

    /** Inside the plot where every one of these flags is off. */
    private Location museum() {
        return new Location(creative, 10.5d, 64.0d, 10.5d);
    }

    /** Inside the plot next to it, where every one of them is on. */
    private Location nextDoor() {
        return new Location(creative, 46.5d, 64.0d, 10.5d);
    }

    private static Player player(Location at) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        Mockito.when(player.getLocation()).thenReturn(at);
        Mockito.when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        return player;
    }

    private static <T extends Entity> T entity(Class<T> type, Location at) {
        T entity = Mockito.mock(type);
        Mockito.when(entity.getLocation()).thenReturn(at);
        return entity;
    }

    private static Arrow arrowFrom(Player shooter) {
        Arrow arrow = Mockito.mock(Arrow.class);
        Mockito.when(arrow.getShooter()).thenReturn(shooter);
        return arrow;
    }

    private static EntityDamageByEntityEvent hit(Entity hurt, Entity damager) {
        EntityDamageByEntityEvent event = Mockito.mock(EntityDamageByEntityEvent.class);
        Mockito.when(event.getEntity()).thenReturn(hurt);
        Mockito.when(event.getDamager()).thenReturn(damager);
        return event;
    }

    private static EntityDamageEvent fall(Player falling) {
        EntityDamageEvent event = Mockito.mock(EntityDamageEvent.class);
        Mockito.when(event.getCause()).thenReturn(EntityDamageEvent.DamageCause.FALL);
        Mockito.when(event.getEntity()).thenReturn(falling);
        return event;
    }

    private static FoodLevelChangeEvent food(Player eater, int before, int after) {
        Mockito.when(eater.getFoodLevel()).thenReturn(before);
        FoodLevelChangeEvent event = Mockito.mock(FoodLevelChangeEvent.class);
        Mockito.when(event.getEntity()).thenReturn(eater);
        Mockito.when(event.getFoodLevel()).thenReturn(after);
        return event;
    }

    private static PlayerInteractEvent touch(Material type, Action action, Location at) {
        Block block = Mockito.mock(Block.class);
        Mockito.when(block.getType()).thenReturn(type);
        Mockito.when(block.getLocation()).thenReturn(at);
        PlayerInteractEvent event = Mockito.mock(PlayerInteractEvent.class);
        Mockito.when(event.getClickedBlock()).thenReturn(block);
        Mockito.when(event.getAction()).thenReturn(action);
        return event;
    }

    private static PlayerMoveEvent moved(Player player) {
        PlayerMoveEvent event = Mockito.mock(PlayerMoveEvent.class);
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.hasChangedBlock()).thenReturn(true);
        return event;
    }

    private static PlotWorlds worlds() {
        return new PlotWorlds() {
            @Override
            public Optional<PlotWorldSpec> find(String world) {
                return SPEC.world().equals(world) ? Optional.of(SPEC) : Optional.empty();
            }

            @Override
            public List<PlotWorldSpec> all() {
                return List.of(SPEC);
            }
        };
    }
}
