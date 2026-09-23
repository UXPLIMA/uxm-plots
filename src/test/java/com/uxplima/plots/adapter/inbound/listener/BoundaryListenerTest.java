package com.uxplima.plots.adapter.inbound.listener;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.FallingBlock;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.world.StructureGrowEvent;

import com.uxplima.plots.adapter.inbound.PlotBoundaries;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.Mockito;

/**
 * What reaches across a plot's line is stopped, and what stays inside is left alone.
 *
 * <p>Requirement seventeen names each way across and gives each its own switch. None has a player to ask, so the
 * rule is where a change started and where it lands. A falling block was compared with itself: where it was when
 * it landed against the block it landed on, which is one place, so sand launched from next door came down inside a
 * plot and the switch never stopped a grain. It is compared with where it started now.
 */
final class BoundaryListenerTest {

    private static final PlotWorldSpec SPEC = Worlds.of("creative");

    private World creative;
    private BoundaryListener listener;
    private boolean on = true;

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
    @DisplayName("a falling block launched from next door is stopped where it lands, and one from inside is not")
    void fallingBlocks() {
        EntityChangeBlockEvent fromNextDoor = landing(at(46), at(10));
        EntityChangeBlockEvent fromInside = landing(at(12), at(10));

        listener.onEntityChangeBlock(fromNextDoor);
        listener.onEntityChangeBlock(fromInside);

        Mockito.verify(fromNextDoor).setCancelled(true);
        Mockito.verify(fromInside, Mockito.never()).setCancelled(true);
    }

    @Test
    @DisplayName("a piston that pushes a block over the line is stopped")
    void pistons() {
        Block piston = block(30, Material.PISTON);
        Block pushed = block(31, Material.STONE);
        Block beyond = block(32, Material.AIR);
        Mockito.when(pushed.getRelative(BlockFace.EAST)).thenReturn(beyond);
        BlockPistonExtendEvent extend = Mockito.mock(BlockPistonExtendEvent.class);
        Mockito.when(extend.getBlock()).thenReturn(piston);
        Mockito.when(extend.getBlocks()).thenReturn(List.of(pushed));
        Mockito.when(extend.getDirection()).thenReturn(BlockFace.EAST);

        listener.onPistonExtend(extend);

        Mockito.verify(extend).setCancelled(true);
    }

    @Test
    @DisplayName("water flowing out over the wall is stopped, and water inside the plot is not")
    void liquids() {
        BlockFromToEvent out = flow(block(31, Material.WATER), block(32, Material.AIR));
        BlockFromToEvent inside = flow(block(10, Material.WATER), block(11, Material.AIR));

        listener.onFlow(out);
        listener.onFlow(inside);

        Mockito.verify(out).setCancelled(true);
        Mockito.verify(inside, Mockito.never()).setCancelled(true);
    }

    @Test
    @DisplayName("an explosion inside a plot takes its own blocks and nothing of the road beside it")
    void explosions() {
        Block plotBlock = block(29, Material.STONE);
        Block roadBlock = block(33, Material.STONE);
        List<Block> blown = new ArrayList<>(List.of(plotBlock, roadBlock));
        EntityExplodeEvent boom = Mockito.mock(EntityExplodeEvent.class);
        Location centre = at(30);
        Mockito.when(boom.getLocation()).thenReturn(centre);
        Mockito.when(boom.blockList()).thenReturn(blown);

        listener.onEntityExplode(boom);

        assertThat(blown).containsExactly(plotBlock);
    }

    @Test
    @DisplayName("a tree growing over the line and an enderman carrying across it are stopped")
    void treesAndTeleports() {
        BlockState leaf = Mockito.mock(BlockState.class);
        Mockito.when(leaf.getLocation()).thenReturn(at(33));
        StructureGrowEvent grow = Mockito.mock(StructureGrowEvent.class);
        Mockito.when(grow.getLocation()).thenReturn(at(30));
        Mockito.when(grow.getBlocks()).thenReturn(List.of(leaf));
        EntityTeleportEvent hop = Mockito.mock(EntityTeleportEvent.class);
        Mockito.when(hop.getEntity()).thenReturn(Mockito.mock(Enderman.class));
        Mockito.when(hop.getFrom()).thenReturn(at(10));
        Mockito.when(hop.getTo()).thenReturn(at(46));

        listener.onGrow(grow);
        listener.onEntityTeleport(hop);

        Mockito.verify(grow).setCancelled(true);
        Mockito.verify(hop).setCancelled(true);
    }

    @Test
    @DisplayName("a server that switched them off stops none of them")
    void switchedOff() {
        on = false;
        EntityChangeBlockEvent fromNextDoor = landing(at(46), at(10));
        BlockFromToEvent out = flow(block(31, Material.WATER), block(32, Material.AIR));

        listener.onEntityChangeBlock(fromNextDoor);
        listener.onFlow(out);

        Mockito.verify(fromNextDoor, Mockito.never()).setCancelled(true);
        Mockito.verify(out, Mockito.never()).setCancelled(true);
    }

    /** A position on the row z 10, at this x: plot 0;0 is x 0 to 31, the road 32 to 35, plot 1;0 from 36. */
    private Location at(int x) {
        return new Location(creative, x + 0.5d, 64.0d, 10.5d);
    }

    private Block block(int x, Material type) {
        Block block = Mockito.mock(Block.class);
        Location where = at(x);
        Mockito.when(block.getLocation()).thenReturn(where);
        Mockito.when(block.getType()).thenReturn(type);
        return block;
    }

    private EntityChangeBlockEvent landing(Location started, Location lands) {
        FallingBlock sand = Mockito.mock(FallingBlock.class);
        Mockito.when(sand.getOrigin()).thenReturn(started);
        Mockito.when(sand.getLocation()).thenReturn(lands);
        Block ground = Mockito.mock(Block.class);
        Mockito.when(ground.getLocation()).thenReturn(lands);
        EntityChangeBlockEvent event = Mockito.mock(EntityChangeBlockEvent.class);
        Mockito.when(event.getEntity()).thenReturn(sand);
        Mockito.when(event.getBlock()).thenReturn(ground);
        return event;
    }

    private static BlockFromToEvent flow(Block from, Block to) {
        BlockFromToEvent event = Mockito.mock(BlockFromToEvent.class);
        Mockito.when(event.getBlock()).thenReturn(from);
        Mockito.when(event.getToBlock()).thenReturn(to);
        return event;
    }

    private PluginSettings.CrossBoundary settings() {
        return new PluginSettings.CrossBoundary(on, on, on, on, on, on, on, on, on, on, on, on, on);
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
