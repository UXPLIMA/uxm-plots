package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotGrid;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Putting somebody banned from a plot out onto the road beside it.
 *
 * <p>Requirement twelve says a ban keeps a player out. The entrance refuses them on the way in, and walking
 * about inside is not coming in, so a player banned while they stood in the build stayed there. This moves
 * them to the middle of the road on the plot's east side, level with its centre, at the height the world
 * generates its ground: outside, and in sight of what they were banned from.
 *
 * <p>Somebody who is not online, or is standing anywhere else, is left alone: the entrance keeps them out
 * from now on. Where somebody stands is read from the presence map, which any thread may read, and the move
 * is handed to the thread that owns the player.
 */
@NullMarked
public final class PlotEviction {

    private final Server server;
    private final Standing standing;
    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final Scheduler scheduler;
    private final Messages messages;

    /**
     * Moving the player, which is the server's teleport.
     *
     * <p>A seam because MockBukkit does not move a player asynchronously and reports a test that tries as
     * skipped, and a test that never ran cannot say where the player ended up.
     */
    private final java.util.function.BiFunction<Player, Location, java.util.concurrent.CompletableFuture<Boolean>> move;

    public PlotEviction(
            Server server,
            Standing standing,
            PlotRepository plots,
            PlotWorlds worlds,
            Scheduler scheduler,
            Messages messages,
            java.util.function.BiFunction<Player, Location, java.util.concurrent.CompletableFuture<Boolean>> move) {
        this.move = Objects.requireNonNull(move, "move");
        this.server = Objects.requireNonNull(server, "server");
        this.standing = Objects.requireNonNull(standing, "standing");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    /** Put {@code player} out of {@code plot}, when they are standing in it. */
    @SuppressWarnings("FutureReturnValueIgnored")
    public void putOut(UUID player, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        @Nullable Player there = server.getPlayer(player);
        if (there == null) {
            return;
        }
        PlotId in = standing.at(player).orElse(null);
        if (in == null || !plots.find(in).map(Plot::id).map(plot::equals).orElse(false)) {
            return;
        }
        PlotWorldSpec spec = worlds.find(in.world()).orElse(null);
        @Nullable World world = server.getWorld(in.world());
        if (spec == null || world == null) {
            return;
        }
        Location road = roadBeside(world, spec, eastEdgeOf(in, plot));
        // Told once they are out, and not before: a line saying they were put out, sent while the move is still
        // on its way, is the line that lies on the one run the move did not happen.
        scheduler.entity(
                there,
                () -> move.apply(there, road).whenComplete((moved, failure) -> {
                    if (failure == null && Boolean.TRUE.equals(moved)) {
                        messages.send(there, Keys.PLOT_BANNED_OUT);
                    }
                }));
    }

    /**
     * The easternmost square of the build, going east from the one they stand on.
     *
     * <p>A merge opens the road between its squares and that road is the build's ground, so the road beside
     * the square underfoot was, in a merge, a spot inside the build they had just been banned from. Every
     * square of a merge answers with the build's own plot, which is how the next one along is known to be
     * part of it. A merge is a handful of squares, so the walk ends.
     */
    private PlotId eastEdgeOf(PlotId square, PlotId build) {
        PlotId edge = square;
        PlotId next = eastOf(edge);
        while (plots.find(next).map(Plot::id).filter(build::equals).isPresent()) {
            edge = next;
            next = eastOf(next);
        }
        return edge;
    }

    private static PlotId eastOf(PlotId square) {
        return new PlotId(
                square.world(),
                new com.uxplima.plots.domain.PlotCoordinates(
                        square.coordinates().x() + 1, square.coordinates().z()));
    }

    /** The middle of the road on a plot's east side, level with its centre, on the generated ground. */
    static Location roadBeside(World world, PlotWorldSpec spec, PlotId plot) {
        PlotGrid grid = spec.grid();
        PlotBounds bounds = grid.bounds(plot.coordinates());
        int x = bounds.maxX() + 1 + Math.max(0, (grid.roadSize() - 1) / 2);
        int z = grid.centreBlock(plot.coordinates()).z();
        return new Location(world, x + 0.5d, spec.layers().walkableY(), z + 0.5d);
    }
}
