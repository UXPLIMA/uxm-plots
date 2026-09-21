package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;

import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.Nullable;

/**
 * Sends a player to a plot, and puts them on top of whatever is there rather than inside it.
 *
 * <p>The middle of the plot is where they land, because it is the one position every plot has free at the
 * moment it is generated. It is not free a year later: the owner has built a castle on it. So the height is
 * worked out from the blocks rather than from the world's layers, and the player arrives on the roof of the
 * castle instead of in the middle of its foundations.
 *
 * <p>Reading a block means the chunk has to be loaded and the read has to happen on the thread that owns
 * that chunk. Under Folia those are two different requirements and neither is the thread the command ran
 * on, so the chunk is asked for first and everything else happens in what that promise hands back. This is
 * the one shape that is correct on Folia and on Paper alike.
 */
public final class PlotTeleports {

    /** How far above the ground to keep looking for somewhere to stand. */
    private static final int HEADROOM = 2;

    private final Server server;

    public PlotTeleports(Server server) {
        this.server = Objects.requireNonNull(server, "server");
    }

    /**
     * Send {@code player} to the middle of {@code plot}.
     *
     * @return true once they are there, false when the world has gone or the teleport was refused
     */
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

    /**
     * Where to put them down.
     *
     * <p>Called from inside the promise the chunk load handed back, which is the thread that owns those
     * blocks. The yaw and the pitch are the player's own, so a teleport never spins them round.
     */
    private Location landingIn(World world, PlotCoordinates middle, PlotWorldSpec spec) {
        int y = standingHeight(world, middle, spec);
        return new Location(world, middle.x() + 0.5d, y, middle.z() + 0.5d);
    }

    /**
     * The first height with room to stand, starting from the ground the generator laid.
     *
     * <p>It walks up rather than reading the highest block, because the highest block over a plot may be a
     * roof with a hall underneath it, and dropping a visitor onto the roof of a build is worse than putting
     * them in its doorway. It stops at the top of the world, and a column that is solid all the way answers
     * with the ground: somebody who filled their plot to the sky has earned whatever happens next.
     */
    private int standingHeight(World world, PlotCoordinates middle, PlotWorldSpec spec) {
        int ground = spec.layers().walkableY();
        int ceiling = world.getMaxHeight() - HEADROOM;
        for (int y = ground; y < ceiling; y++) {
            if (isClear(world, middle.x(), y, middle.z()) && isClear(world, middle.x(), y + 1, middle.z())) {
                return y;
            }
        }
        return ground;
    }

    private boolean isClear(World world, int x, int y, int z) {
        return world.getBlockAt(x, y, z).isPassable();
    }
}
