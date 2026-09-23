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

/**
 * Which plot each player is standing in, and since when.
 *
 * <p>It is what makes a rating worth anything. A player who has stood in a build for half a minute has
 * looked at it; a player who rated it from a spawn point has not, and every product in this market lets
 * them. It is also what the visit count, the entry effects and the plot chat will read, so it is one
 * listener rather than one per feature.
 *
 * <p>A move event fires several times a second per player, so the work is the smallest it can be: moves
 * that did not change a block are skipped outright, and what is left is the grid arithmetic and one map
 * lookup. Nothing here touches a disk.
 *
 * <p>The clock is the wall clock rather than a tick count, because this runs on whichever region owns the
 * player and a tick there is not a tick anywhere else.
 */
@NullMarked
public final class PlotPresence implements Listener, Standing {

    /** Where somebody is standing, and when they got there. */
    private record Where(PlotId plot, Instant since) {}

    private final PlotLocations where;
    private final Clock clock;
    private final Map<UUID, Where> standing = new ConcurrentHashMap<>();

    /** The build a square belongs to, which is the square itself when it is not merged. */
    private final java.util.function.UnaryOperator<PlotId> buildOf;

    public PlotPresence(PlotLocations where) {
        this(where, Clock.systemUTC());
    }

    public PlotPresence(PlotLocations where, Clock clock) {
        this(where, clock, java.util.function.UnaryOperator.identity());
    }

    /**
     * The same, noting the build a square belongs to rather than the square.
     *
     * <p>A rating asks how long somebody has stood in a build, by the build's own id. Noted by square, a walk
     * across a merge restarted the clock at every road it crossed, and somebody standing anywhere but the
     * root read as never having been there: a merged build could not be rated from most of itself.
     */
    public PlotPresence(PlotLocations where, Clock clock, java.util.function.UnaryOperator<PlotId> buildOf) {
        this.buildOf = Objects.requireNonNull(buildOf, "buildOf");
        this.where = Objects.requireNonNull(where, "where");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * How long {@code player} has been standing in {@code plot}, in seconds.
     *
     * <p>Zero when they are somewhere else, which is the answer a rating rule wants: the question is not
     * how long they have ever spent there, it is whether they are looking at it now.
     */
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

    /** How many players are being followed, which the doctor reports. */
    public int following() {
        return standing.size();
    }

    /**
     * Everybody who is standing in a plot right now, and which one.
     *
     * <p>A copy, because the caller walks it while players keep moving. It is bounded by who is online.
     */
    @Override
    public Map<UUID, PlotId> everyone() {
        Map<UUID, PlotId> found = new java.util.LinkedHashMap<>();
        standing.forEach((player, here) -> found.put(player, here.plot()));
        return Map.copyOf(found);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            // A move that turned the head is most of them, and none of those can change which plot
            // somebody is in.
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

    /**
     * Note where somebody is now.
     *
     * <p>The clock is only restarted when the plot changes. Somebody who walks around inside one build has
     * been looking at it the whole time, and restarting on every step would mean nobody could ever rate
     * anything.
     */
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
