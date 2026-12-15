package com.uxplima.plots.adapter.inbound;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;

import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.Nullable;

public final class PlotTeleports {

    private static final int HEADROOM = 2;

    private final Server server;

    public PlotTeleports(Server server) {
        this.server = Objects.requireNonNull(server, "server");
    }

    public CompletableFuture<Boolean> send(Player player, PlotWorldSpec spec, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(spec, "spec");
        Objects.requireNonNull(plot, "plot");

        @Nullable World world = server.getWorld(spec.world());
        if (world == null) {
            return CompletableFuture.completedFuture(false);
        }
        PlotCoordinates middle = spec.grid().centreBlock(plot.coordinates());
        return world.getChunkAtAsync(middle.x() >> 4, middle.z() >> 4)
                .thenCompose(chunk ->
                        player.teleportAsync(landingIn(world, middle, spec), PlayerTeleportEvent.TeleportCause.PLUGIN));
    }

    private Location landingIn(World world, PlotCoordinates middle, PlotWorldSpec spec) {
        int y = standingHeight(world, middle, spec);
        return new Location(world, middle.x() + 0.5d, y, middle.z() + 0.5d);
    }

    private int standingHeight(World world, PlotCoordinates middle, PlotWorldSpec spec) {
        Column column = new Column() {
            @Override
            public boolean passable(int y) {
                return world.getBlockAt(middle.x(), y, middle.z()).isPassable();
            }

            @Override
            public Material type(int y) {
                return world.getBlockAt(middle.x(), y, middle.z()).getType();
            }
        };
        return standingHeight(column, spec.layers().walkableY(), world.getMaxHeight() - HEADROOM);
    }

    interface Column {

        boolean passable(int y);

        Material type(int y);
    }

    private static final Set<Material> HARMFUL = EnumSet.of(
            Material.LAVA,
            Material.FIRE,
            Material.SOUL_FIRE,
            Material.POWDER_SNOW,
            Material.SWEET_BERRY_BUSH,
            Material.WITHER_ROSE);

    private static final Set<Material> HARMFUL_UNDERFOOT = EnumSet.of(
            Material.MAGMA_BLOCK,
            Material.CAMPFIRE,
            Material.SOUL_CAMPFIRE,
            Material.CACTUS,
            Material.POINTED_DRIPSTONE);

    static int standingHeight(Column column, int ground, int ceiling) {
        for (int y = ground; y < ceiling; y++) {
            if (roomAt(column, y) && roomAt(column, y + 1) && floorUnder(column, y)) {
                return y;
            }
        }
        return ground;
    }

    private static boolean roomAt(Column column, int y) {
        return column.passable(y) && !HARMFUL.contains(column.type(y));
    }

    private static boolean floorUnder(Column column, int y) {
        return !column.passable(y - 1) && !HARMFUL_UNDERFOOT.contains(column.type(y - 1));
    }
}
