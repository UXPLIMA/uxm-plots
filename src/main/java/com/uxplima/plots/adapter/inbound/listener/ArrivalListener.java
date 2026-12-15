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

@NullMarked
public final class ArrivalListener implements Listener {

    private final CrossServerVisits across;
    private final Scheduler scheduler;
    private final BiConsumer<Player, PlotId> takeThemThere;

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
