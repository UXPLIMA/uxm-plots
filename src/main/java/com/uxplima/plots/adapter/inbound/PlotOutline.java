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

@NullMarked
public final class PlotOutline {

    private static final double CENTRE = 0.5d;

    private static final int ABOVE = 1;

    private final PlotWorlds worlds;
    private final Scheduler scheduler;
    private final Supplier<PluginSettings.Outline> settings;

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
        scheduler.entityTimer(player, how.every(), how.every(), task -> {
            if (!player.isOnline() || drawn[0]++ >= draws) {
                task.cancel();
                return;
            }
            if (edge.isEmpty()) {
                return;
            }
            Location first = new Location(in, edge.get(0)[0] + CENTRE, y, edge.get(0)[1] + CENTRE);
            WrittenParticles.read(how.particle(), first).ifPresent(particle -> {
                for (long[] block : edge) {
                    point(player, in, block[0] + CENTRE, y, block[1] + CENTRE, particle);
                }
            });
        });
    }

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
        Particles.spawn(player, new Location(in, x, y, z), particle, 1);
    }
}
