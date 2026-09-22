package com.uxplima.plots.adapter.inbound.listener;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Vehicle;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.vehicle.VehicleCreateEvent;

import com.uxplima.plots.adapter.inbound.PlotAccess;
import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.inbound.Refusals;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mockito;

/**
 * Something on the forbidden list is refused whether it is a block or an entity.
 *
 * <p>Requirement twenty's forbidden list ships with the command block minecart on it, which runs whatever is
 * written in it on an activator rail. A minecart is put down as an entity and not a block, so the listener, which
 * read only blocks, never saw it: the most dangerous line in the list did nothing.
 */
final class ForbiddenEntityTest {

    private static final PlotWorldSpec SPEC = Worlds.of("creative");

    private World creative;
    private PlayerMock player;
    private final Refusals refusals = Mockito.mock(Refusals.class);
    private ForbiddenBlockListener listener;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        creative = server.addSimpleWorld("creative");
        player = server.addPlayer();
        PlotLocations where = new PlotLocations(worlds());
        listener = new ForbiddenBlockListener(
                new PlotFlagLookup(where, plots(), (plot, flag) -> false),
                refusals,
                () -> List.of("COMMAND_BLOCK", "COMMAND_BLOCK_MINECART"));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a command block minecart put down by a player is refused, and they are told")
    void aPlayerIsRefused() {
        EntityPlaceEvent placed = placing(EntityType.COMMAND_BLOCK_MINECART);

        listener.onEntityPlace(placed);

        Mockito.verify(placed).setCancelled(true);
        Mockito.verify(refusals).sayBlockIsForbidden(player, "COMMAND_BLOCK_MINECART");
    }

    @Test
    @DisplayName("a command block minecart laid by a dispenser is refused too")
    void aDispenserIsRefused() {
        VehicleCreateEvent laid = new VehicleCreateEvent(vehicle(EntityType.COMMAND_BLOCK_MINECART));

        listener.onVehicle(laid);

        assertThat(laid.isCancelled()).isTrue();
    }

    @Test
    @DisplayName("an ordinary minecart is not on the list, and staff pass it")
    void theRestPass() {
        EntityPlaceEvent ordinary = placing(EntityType.MINECART);
        listener.onEntityPlace(ordinary);
        Mockito.verify(ordinary, Mockito.never()).setCancelled(true);

        player.addAttachment(MockBukkit.createMockPlugin(), PlotAccess.BYPASS, true);
        EntityPlaceEvent staff = placing(EntityType.COMMAND_BLOCK_MINECART);
        listener.onEntityPlace(staff);
        Mockito.verify(staff, Mockito.never()).setCancelled(true);
    }

    private EntityPlaceEvent placing(EntityType type) {
        Vehicle placedThing = vehicle(type);
        EntityPlaceEvent event = Mockito.mock(EntityPlaceEvent.class);
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.getEntity()).thenReturn(placedThing);
        return event;
    }

    private Vehicle vehicle(EntityType type) {
        Vehicle thing = Mockito.mock(Vehicle.class);
        Mockito.when(thing.getType()).thenReturn(type);
        Mockito.when(thing.getLocation()).thenReturn(new Location(creative, 10.5d, 64.0d, 10.5d));
        return thing;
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
