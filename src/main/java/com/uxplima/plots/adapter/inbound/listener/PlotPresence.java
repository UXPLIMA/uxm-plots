package com.uxplima.plots.adapter.inbound.listener;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.inbound.Standing;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class PlotPresence implements Listener, Standing {

    private record Where(PlotId plot, Instant since) {}

    private final PlotLocations where;
    private final Clock clock;
    private final Map<UUID, Where> standing = new ConcurrentHashMap<>();

    private final java.util.function.UnaryOperator<PlotId> buildOf;

    public PlotPresence(PlotLocations where) {
        this(where, Clock.systemUTC());
    }

    public PlotPresence(PlotLocations where, Clock clock) {
        this(where, clock, java.util.function.UnaryOperator.identity());
    }

    public PlotPresence(PlotLocations where, Clock clock, java.util.function.UnaryOperator<PlotId> buildOf) {
        this.buildOf = Objects.requireNonNull(buildOf, "buildOf");
        this.where = Objects.requireNonNull(where, "where");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public long secondsIn(UUID player, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        Where here = standing.get(player);
        if (here == null || !here.plot().equals(plot)) {
            return 0L;
        }
        return Math.max(0L, Duration.between(here.since(), clock.instant()).toSeconds());
    }

    @Override
    public Optional<PlotId> at(UUID player) {
        return Optional.ofNullable(standing.get(player)).map(Where::plot);
    }

    public int following() {
        return standing.size();
    }

    @Override
    public Map<UUID, PlotId> everyone() {
        Map<UUID, PlotId> found = new java.util.LinkedHashMap<>();
        standing.forEach((player, here) -> found.put(player, here.plot()));
        return Map.copyOf(found);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        moved(event.getPlayer().getUniqueId(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        moved(event.getPlayer().getUniqueId(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        moved(event.getPlayer().getUniqueId(), event.getPlayer().getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        standing.remove(event.getPlayer().getUniqueId());
    }

    private void moved(UUID player, @Nullable Location to) {
        if (to == null) {
            return;
        }
        Optional<PlotId> now = where.plotAt(to);
        if (now.isEmpty()) {
            standing.remove(player);
            return;
        }
        PlotId plot = buildOf.apply(now.get());
        standing.compute(
                player,
                (key, before) ->
                        before != null && before.plot().equals(plot) ? before : new Where(plot, clock.instant()));
    }
}
