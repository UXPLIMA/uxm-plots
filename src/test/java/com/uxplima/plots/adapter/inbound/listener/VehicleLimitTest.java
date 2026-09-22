package com.uxplima.plots.adapter.inbound.listener;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Vehicle;
import org.bukkit.event.vehicle.VehicleCreateEvent;

import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.inbound.Refusals;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.EntityLimits;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.Mockito;

/**
 * A minecart laid by a dispenser counts against the plot like one a player put down.
 *
 * <p>Requirement eighteen caps what stands on a plot, and the class that does it names its reason: four hundred
 * minecarts. A player putting one down was counted and a creature appearing was counted. A dispenser laying one
 * is neither a player nor a creature, so the machine the limit exists for went through unseen.
 *
 * <p>The same requirement asks that the player who caused a refusal is told, and the mobs a player makes, from
 * an egg or by breeding, were refused without a word. Those two are here too.
 */
final class VehicleLimitTest {

    private static final PlotWorldSpec SPEC = Worlds.withEntityLimits("creative", new EntityLimits(0, 1, Map.of()));

    private World creative;
    private EntityLimitListener listener;
    private final Refusals refusals = Mockito.mock(Refusals.class);

    @BeforeEach
    void setUp() {
        creative = MockBukkit.mock().addSimpleWorld("creative");
        PlotLocations where = new PlotLocations(worlds());
        listener = new EntityLimitListener(where, new PlotFlagLookup(where, plots(), (plot, flag) -> false), refusals);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a vehicle made on a full plot is refused, however it was made")
    void aFullPlotRefusesTheCart() {
        Location inside = new Location(creative, 10.5d, 64.0d, 10.5d);
        creative.spawnEntity(inside, EntityType.COW);

        VehicleCreateEvent laid = new VehicleCreateEvent(cart(inside));
        listener.onVehicle(laid);

        assertThat(laid.isCancelled())
                .describedAs(
                        "the plot holds one thing and may hold one, so the cart the dispenser laid is one too many")
                .isTrue();
    }

    @Test
    @DisplayName("a vehicle made on a plot with room is left alone")
    void roomLetsItThrough() {
        VehicleCreateEvent laid = new VehicleCreateEvent(cart(new Location(creative, 10.5d, 64.0d, 10.5d)));

        listener.onVehicle(laid);

        assertThat(laid.isCancelled()).isFalse();
    }

    /**
     * The player who caused it is told, which requirement eighteen asks for.
     *
     * <p>A spawn egg's mob and a bred calf both arrive as a spawn that names nobody, so a full plot refused them
     * in silence: the egg did nothing and the animals did not breed, and nobody said why.
     */
    @Test
    @DisplayName("a spawn egg used on a full plot is refused, and its user is told why")
    void anEggIsRefusedAloud() {
        creative.spawnEntity(new Location(creative, 10.5d, 64.0d, 10.5d), EntityType.COW);
        org.mockbukkit.mockbukkit.entity.PlayerMock player =
                MockBukkit.getMock().addPlayer();
        org.bukkit.event.player.PlayerInteractEvent used =
                Mockito.mock(org.bukkit.event.player.PlayerInteractEvent.class);
        Mockito.when(used.getAction()).thenReturn(org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK);
        Mockito.when(used.getItem()).thenReturn(new org.bukkit.inventory.ItemStack(org.bukkit.Material.COW_SPAWN_EGG));
        Mockito.when(used.getClickedBlock()).thenReturn(creative.getBlockAt(10, 63, 10));
        Mockito.when(used.getBlockFace()).thenReturn(org.bukkit.block.BlockFace.UP);
        Mockito.when(used.getPlayer()).thenReturn(player);

        listener.onEgg(used);

        Mockito.verify(used).setCancelled(true);
        Mockito.verify(refusals).sayPlotIsFull(player);
    }

    @Test
    @DisplayName("two animals bred on a full plot do not breed, and whoever fed them is told")
    void breedingIsRefusedAloud() {
        creative.spawnEntity(new Location(creative, 10.5d, 64.0d, 10.5d), EntityType.COW);
        org.mockbukkit.mockbukkit.entity.PlayerMock player =
                MockBukkit.getMock().addPlayer();
        org.bukkit.entity.LivingEntity calf = Mockito.mock(org.bukkit.entity.LivingEntity.class);
        Mockito.when(calf.getLocation()).thenReturn(new Location(creative, 10.5d, 64.0d, 10.5d));
        Mockito.when(calf.getType()).thenReturn(EntityType.COW);
        org.bukkit.event.entity.EntityBreedEvent bred = Mockito.mock(org.bukkit.event.entity.EntityBreedEvent.class);
        Mockito.when(bred.getEntity()).thenReturn(calf);
        Mockito.when(bred.getBreeder()).thenReturn(player);

        listener.onBreed(bred);

        Mockito.verify(bred).setCancelled(true);
        Mockito.verify(refusals).sayPlotIsFull(player);
    }

    @Test
    @DisplayName("an egg is read as the mob it makes, and anything else as no egg at all")
    void eggsAreRead() {
        assertThat(EntityLimitListener.hatchedBy(org.bukkit.Material.COW_SPAWN_EGG))
                .contains(EntityType.COW);
        assertThat(EntityLimitListener.hatchedBy(org.bukkit.Material.STONE)).isEmpty();
    }

    private static Vehicle cart(Location at) {
        Vehicle cart = Mockito.mock(Vehicle.class);
        Mockito.when(cart.getLocation()).thenReturn(at);
        Mockito.when(cart.getType()).thenReturn(EntityType.MINECART);
        return cart;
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

    private static PlotRepository plots() {
        return new PlotRepository() {
            @Override
            public Optional<Plot> find(PlotId id) {
                return Optional.empty();
            }

            @Override
            public List<Plot> named(String name) {
                return List.of();
            }

            @Override
            public List<Plot> all() {
                return List.of();
            }

            @Override
            public List<Plot> ownedBy(UUID ownerId) {
                return List.of();
            }

            @Override
            public int countIn(UUID ownerId, String world) {
                return 0;
            }

            @Override
            public int countEverywhere(UUID ownerId) {
                return 0;
            }

            @Override
            public void save(Plot plot) {}

            @Override
            public void delete(PlotId id) {}
        };
    }
}
