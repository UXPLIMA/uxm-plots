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

    /** What a landing needs to know about the one column of blocks at the middle of a plot. */
    interface Column {

        /** Whether a player can stand in the block at this height. */
        boolean passable(int y);

        /** What the block at this height is. */
        Material type(int y);
    }

    /** What a player must not be put down in: passable, and it burns, freezes, cuts or withers. */
    private static final Set<Material> HARMFUL = EnumSet.of(
            Material.LAVA,
            Material.FIRE,
            Material.SOUL_FIRE,
            Material.POWDER_SNOW,
            Material.SWEET_BERRY_BUSH,
            Material.WITHER_ROSE);

    /** What a player must not be put down on: it burns or cuts whoever stands on it. */
    private static final Set<Material> HARMFUL_UNDERFOOT = EnumSet.of(
            Material.MAGMA_BLOCK,
            Material.CAMPFIRE,
            Material.SOUL_CAMPFIRE,
            Material.CACTUS,
            Material.POINTED_DRIPSTONE);

    /**
     * The first height with room to stand and something to stand on, starting from the ground the generator
     * laid.
     *
     * <p>It walks up rather than reading the highest block, because the highest block over a plot may be a
     * roof with a hall underneath it, and dropping a visitor onto the roof of a build is worse than putting
     * them in its doorway. It stops at the top of the world, and a column with nowhere safe answers with the
     * ground: somebody who filled their plot to the sky has earned whatever happens next.
     *
     * <p>Room was once only passable, and lava and fire are passable: a plot with a lava pool at its middle
     * put every visitor into it. Room is now two blocks that do no harm, over a floor that does none.
     */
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
