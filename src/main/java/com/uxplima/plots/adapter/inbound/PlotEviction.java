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

@NullMarked
public final class PlotEviction {

    private final Server server;
    private final Standing standing;
    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final Scheduler scheduler;
    private final Messages messages;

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
        scheduler.entity(
                there,
                () -> move.apply(there, road).whenComplete((moved, failure) -> {
                    if (failure == null && Boolean.TRUE.equals(moved)) {
                        messages.send(there, Keys.PLOT_BANNED_OUT);
                    }
                }));
    }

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

    static Location roadBeside(World world, PlotWorldSpec spec, PlotId plot) {
        PlotGrid grid = spec.grid();
        PlotBounds bounds = grid.bounds(plot.coordinates());
        int x = bounds.maxX() + 1 + Math.max(0, (grid.roadSize() - 1) / 2);
        int z = grid.centreBlock(plot.coordinates()).z();
        return new Location(world, x + 0.5d, spec.layers().walkableY(), z + 0.5d);
    }
}
