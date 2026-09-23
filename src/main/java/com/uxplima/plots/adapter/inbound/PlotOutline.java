package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.adapter.outbound.WrittenParticles;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.particle.ParticleOptions;
import com.uxplima.uxmlib.particle.Particles;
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
 * <p>A merged build is drawn whole, round its edge: a line round the square underfoot told the owner of four
 * squares that they owned one, and a line round each square drew lines across the roads the merge opened,
 * through the middle of the build. The edge is worked out once when it is shown, as the blocks of the build
 * that have a block beside them that is not, and each draw lights those.
 *
 * <p>The line is walked once per draw and the draws are a repeating task that cancels itself. Nothing is
 * remembered between them, so a player who logs out mid-draw leaves a task that finds nobody and stops.
 */
@NullMarked
public final class PlotOutline {

    /** Where in a block its point goes, which is its middle, so the line sits over the edge blocks. */
    private static final double CENTRE = 0.5d;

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
        List<PlotBounds> pieces = spec.grid()
                .piecesOf(squaresOf.apply(plot).stream()
                        .filter(square -> square.world().equals(plot.world()))
                        .map(PlotId::coordinates)
                        .toList());
        List<long[]> edge = edgeOf(pieces);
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
            if (edge.isEmpty()) {
                return;
            }
            // Read against the first block, where a particle whose data needs a place looks for it. A file that
            // names data this server cannot read draws nothing rather than having the server refuse the particle.
            Location first = new Location(in, edge.get(0)[0] + CENTRE, y, edge.get(0)[1] + CENTRE);
            WrittenParticles.read(how.particle(), first).ifPresent(particle -> {
                for (long[] block : edge) {
                    point(player, in, block[0] + CENTRE, y, block[1] + CENTRE, particle);
                }
            });
        });
    }

    /**
     * Every block on the build's edge, once each.
     *
     * <p>Only the ring of each piece can hold an edge block, so that is all that is walked; a ring block
     * with the rest of the build all round it is where two pieces meet, and it is left dark.
     */
    private static List<long[]> edgeOf(List<PlotBounds> pieces) {
        com.uxplima.plots.domain.BuildShape shape = new com.uxplima.plots.domain.BuildShape(pieces);
        java.util.Map<Long, long[]> found = new java.util.LinkedHashMap<>();
        for (PlotBounds piece : pieces) {
            for (int x = piece.minX(); x <= piece.maxX(); x++) {
                for (int z = piece.minZ(); z <= piece.maxZ(); z++) {
                    if (piece.isEdge(x, z) && shape.isEdge(x, z)) {
                        found.putIfAbsent(((long) x << 32) ^ (z & 0xffffffffL), new long[] {x, z});
                    }
                }
            }
        }
        return List.copyOf(found.values());
    }

    private static void point(Player player, World in, double x, int y, double z, ParticleOptions particle) {
        // Sent to the one player rather than spawned in the world. A particle spawned in the world is drawn
        // for everybody who can see that spot, and somebody checking where their plot ends has not asked to
        // light the neighbourhood up.
        Particles.spawn(player, new Location(in, x, y, z), particle, 1);
    }
}
