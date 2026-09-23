package com.uxplima.plots.adapter.inbound.listener;

import java.util.List;
import java.util.Optional;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.ProjectileHitEvent;

import com.uxplima.plots.adapter.inbound.PlotBoundaries;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.Mockito;

/**
 * A projectile may not reach into a plot it was not fired from, whether it lands on a block or on what lives there.
 *
 * <p>Requirement seventeen: a change may not leave the plot it started in, and a projectile is one of the named
 * ways across. The check read only a block that was hit, so an arrow from the road into a plot's animals, its
 * villagers or its armour stands went through: a stranger outside the wall could kill what the owner kept. A player
 * hit across the line is left to the pvp flag, which is where that question is answered.
 */
final class ProjectileAcrossTheLineTest {

    private static final PlotWorldSpec SPEC = Worlds.of("creative");

    private World creative;
    private BoundaryListener listener;
    private boolean projectiles = true;

    @BeforeEach
    void setUp() {
        creative = MockBukkit.mock().addSimpleWorld("creative");
        listener = new BoundaryListener(new PlotBoundaries(new PlotLocations(worlds())), this::settings);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an arrow from the road that lands on a block in a plot is stopped")
    void aBlockIsProtected() {
        ProjectileHitEvent hit = hit(road(), creative.getBlockAt(10, 64, 10), null);

        listener.onProjectileHit(hit);

        Mockito.verify(hit).setCancelled(true);
    }

    @Test
    @DisplayName("an arrow from the road that hits an animal in a plot is stopped")
    void whatLivesThereIsProtected() {
        Cow cow = Mockito.mock(Cow.class);
        Mockito.when(cow.getLocation()).thenReturn(inside());
        ProjectileHitEvent hit = hit(road(), null, cow);

        listener.onProjectileHit(hit);

        Mockito.verify(hit).setCancelled(true);
    }

    @Test
    @DisplayName("an arrow fired inside the plot at its own animal is the owner's business")
    void insideIsLeftAlone() {
        Cow cow = Mockito.mock(Cow.class);
        Mockito.when(cow.getLocation()).thenReturn(inside());
        ProjectileHitEvent hit = hit(new Location(creative, 5.5d, 64.0d, 5.5d), null, cow);

        listener.onProjectileHit(hit);

        Mockito.verify(hit, Mockito.never()).setCancelled(true);
    }

    @Test
    @DisplayName("a player hit across the line is the pvp flag's question, not this layer's")
    void aPlayerIsLeftToPvp() {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getLocation()).thenReturn(inside());
        ProjectileHitEvent hit = hit(road(), null, player);

        listener.onProjectileHit(hit);

        Mockito.verify(hit, Mockito.never()).setCancelled(true);
    }

    @Test
    @DisplayName("a server that switched projectiles off stops none of them")
    void theSwitch() {
        projectiles = false;
        Cow cow = Mockito.mock(Cow.class);
        Mockito.when(cow.getLocation()).thenReturn(inside());
        ProjectileHitEvent hit = hit(road(), null, cow);

        listener.onProjectileHit(hit);

        Mockito.verify(hit, Mockito.never()).setCancelled(true);
    }

    private ProjectileHitEvent hit(Location from, @Nullable Block block, @Nullable Entity entity) {
        Arrow arrow = Mockito.mock(Arrow.class);
        Mockito.when(arrow.getOrigin()).thenReturn(from);
        ProjectileHitEvent event = Mockito.mock(ProjectileHitEvent.class);
        Mockito.when(event.getEntity()).thenReturn(arrow);
        Mockito.when(event.getHitBlock()).thenReturn(block);
        Mockito.when(event.getHitEntity()).thenReturn(entity);
        return event;
    }

    /** On the road beside plot 0;0, which starts at 0 and is 32 wide. */
    private Location road() {
        return new Location(creative, 33.5d, 64.0d, 10.5d);
    }

    private Location inside() {
        return new Location(creative, 10.5d, 64.0d, 10.5d);
    }

    private PluginSettings.CrossBoundary settings() {
        return new PluginSettings.CrossBoundary(
                true, true, true, true, true, true, true, true, true, true, projectiles, true, true);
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
