package com.uxplima.plots.adapter.inbound.listener;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
 * A merged build is limited as a whole, with room for every plot of land it holds.
 *
 * <p>Requirement eighteen caps what stands on a plot. A merge was counted by the square an entity stood on,
 * against the cap of one plot: every square of it had the whole cap, and what stood on the roads the merge
 * opened was counted against none.
 */
final class EntityLimitOverAMergeTest {

    /** One thing in all, per plot of land, on plots of thirty two with a road of four. */
    private static final PlotWorldSpec SPEC = Worlds.withEntityLimits("creative", new EntityLimits(0, 1, Map.of()));

    private final PlotId west = PlotId.of("creative", 0, 0);
    private final PlotId east = PlotId.of("creative", 1, 0);
    private final Set<PlotId> both = Set.of(west, east);

    private World creative;
    private EntityLimitListener listener;

    @BeforeEach
    void setUp() {
        creative = MockBukkit.mock().addSimpleWorld("creative");
        PlotLocations where = new PlotLocations(worlds(), (one, other) -> both.containsAll(Set.of(one, other)));
        listener = new EntityLimitListener(
                where,
                new PlotFlagLookup(where, plots(), (plot, flag) -> false),
                Mockito.mock(Refusals.class),
                square -> both.contains(square) ? both : Set.of(square));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a merge of two holds two things, wherever in it they stand")
    void twoPlotsHoldTwo() {
        creative.spawnEntity(new Location(creative, 50.5d, 64.0d, 10.5d), EntityType.COW);

        VehicleCreateEvent second = new VehicleCreateEvent(cart(new Location(creative, 10.5d, 64.0d, 10.5d)));
        listener.onVehicle(second);

        assertThat(second.isCancelled())
                .describedAs("one on the far square, and room for one more")
                .isFalse();
    }

    @Test
    @DisplayName("what stands on the road the merge opened counts, and the build's squares share one count")
    void theRoadCountsAndTheSquaresShare() {
        creative.spawnEntity(new Location(creative, 50.5d, 64.0d, 10.5d), EntityType.COW);
        creative.spawnEntity(new Location(creative, 33.5d, 64.0d, 10.5d), EntityType.COW);

        VehicleCreateEvent third = new VehicleCreateEvent(cart(new Location(creative, 10.5d, 64.0d, 10.5d)));
        listener.onVehicle(third);

        assertThat(third.isCancelled())
                .describedAs("one on the far square and one on the road is the build's two; the square underfoot"
                        + " holding none of them does not give it a cap of its own")
                .isTrue();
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
