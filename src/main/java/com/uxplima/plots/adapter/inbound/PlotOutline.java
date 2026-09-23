package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

/**
 * Drawing a plot's edge in the air for a few seconds.
 *
 * <p>Particles and nothing else. <b>No block is placed.</b> Every competitor in this market that draws a
 * boundary does it by putting a fence or a wool line down, and every one of them eventually leaves it
 * behind: the server stops mid-draw, the player logs out, the plot is reset while the line is up, and the
 * builder finds a ring of wool through their house. A particle that was never drawn is a particle nobody
 * misses.
 *
 * <p>It is drawn for the player who asked and for nobody else. Somebody checking where their plot ends is
 * not asking to light the neighbourhood up.
 *
 * <p>A merged build is drawn whole: every square it holds gets its own line, and a line round the one
 * underfoot told the owner of four squares that they owned one. The merge opened the roads between those
 * squares, so the lines along them run inside the build; the outer edge is what matters and it is drawn.
 *
 * <p>The line is walked once per draw and the draws are a repeating task that cancels itself. Nothing is
 * remembered between them, so a player who logs out mid-draw leaves a task that finds nobody and stops.
 */
@NullMarked
public final class PlotOutline {

    /** How far apart the points on the line are. Close enough to read as a line, far enough to be cheap. */
    private static final double STEP = 1.0d;

    /** How far above the ground the line is drawn, so it is visible over a wall rather than inside it. */
    private static final int ABOVE = 1;

    private final PlotWorlds worlds;
    private final Scheduler scheduler;
    private final Supplier<PluginSettings.Outline> settings;

    /** Every square of the build a square belongs to, the square alone when it is not merged. */
    private final Function<PlotId, Set<PlotId>> squaresOf;

    public PlotOutline(
            PlotWorlds worlds,
            Scheduler scheduler,
            Supplier<PluginSettings.Outline> settings,
            Function<PlotId, Set<PlotId>> squaresOf) {
        this.squaresOf = Objects.requireNonNull(squaresOf, "squaresOf");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /** Show one player where a plot ends, for as long as the operator said. */
    public void show(Player player, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");

        PlotWorldSpec spec = worlds.find(plot.world()).orElse(null);
        World in = player.getWorld();
        if (spec == null || !in.getName().equals(plot.world())) {
            return;
        }
        PluginSettings.Outline how = settings.get();
        List<PlotBounds> squares = squaresOf.apply(plot).stream()
                .filter(square -> square.world().equals(plot.world()))
                .map(square -> spec.grid().bounds(square.coordinates()))
                .toList();
        int y = spec.layers().walkableY() + ABOVE;
        long[] drawn = {0};
        long draws = Math.max(1L, how.showFor().toMillis() / how.every().toMillis());
        // The player's own region, because the draw follows the player rather than the plot: they may walk
        // while it is up, and a particle sent from another region's thread is a particle sent from the
        // wrong place.
        scheduler.entityTimer(player, how.every(), how.every(), task -> {
            if (!player.isOnline() || drawn[0]++ >= draws) {
                task.cancel();
                return;
            }
            for (PlotBounds bounds : squares) {
                outline(player, in, bounds, y, how.particle());
            }
        });
    }

    /** One pass round the square, sent to one player. */
    private static void outline(Player player, World in, PlotBounds bounds, int y, Particle particle) {
        for (double x = bounds.minX(); x <= bounds.maxX() + 1; x += STEP) {
            point(player, in, x, y, bounds.minZ(), particle);
            point(player, in, x, y, bounds.maxZ() + 1.0d, particle);
        }
        for (double z = bounds.minZ(); z <= bounds.maxZ() + 1; z += STEP) {
            point(player, in, bounds.minX(), y, z, particle);
            point(player, in, bounds.maxX() + 1.0d, y, z, particle);
        }
    }

    private static void point(Player player, World in, double x, int y, double z, Particle particle) {
        // Sent to the one player rather than spawned in the world. A particle spawned in the world is drawn
        // for everybody who can see that spot, and somebody checking where their plot ends has not asked to
        // light the neighbourhood up.
        player.spawnParticle(particle, new Location(in, x, y, z), 1, 0.0d, 0.0d, 0.0d, 0.0d);
    }
}
