package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;
import java.util.function.BiConsumer;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import com.uxplima.plots.adapter.inbound.CrossServerVisits;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

/**
 * Putting somebody on the plot they were sent here for.
 *
 * <p>Almost everybody who joins has no note waiting, which is why the look-up is one indexed read on the
 * async lane and nothing happens on the join itself. A join is the busiest moment a player has and this
 * plugin must not be in the middle of it.
 *
 * <p>The note is taken and deleted whether or not it is used. A transfer that failed, a proxy that
 * refused and somebody who closed the game on the way all leave one, and a note that survived would put
 * them on somebody's plot next week with no idea why.
 */
@NullMarked
public final class ArrivalListener implements Listener {

    private final CrossServerVisits across;
    private final Scheduler scheduler;
    private final BiConsumer<Player, PlotId> takeThemThere;

    /** Whether this server holds a world, so a note for a world held elsewhere is not followed here. */
    private final java.util.function.Predicate<String> worldIsHere;

    public ArrivalListener(
            CrossServerVisits across,
            Scheduler scheduler,
            java.util.function.Predicate<String> worldIsHere,
            BiConsumer<Player, PlotId> takeThemThere) {
        this.worldIsHere = Objects.requireNonNull(worldIsHere, "worldIsHere");
        this.across = Objects.requireNonNull(across, "across");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.takeThemThere = Objects.requireNonNull(takeThemThere, "takeThemThere");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player arriving = event.getPlayer();
        scheduler.async(() -> across.arrived(arriving, worldIsHere, takeThemThere));
    }
}
