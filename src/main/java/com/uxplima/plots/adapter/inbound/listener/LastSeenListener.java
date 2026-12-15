package com.uxplima.plots.adapter.inbound.listener;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import com.uxplima.plots.adapter.outbound.store.SqlLastSeen;
import com.uxplima.uxmlib.scheduler.Scheduler;

public final class LastSeenListener implements Listener {

    private final SqlLastSeen seen;
    private final Scheduler scheduler;
    private final Clock clock;

    public LastSeenListener(SqlLastSeen seen, Scheduler scheduler, Clock clock) {
        this.seen = Objects.requireNonNull(seen, "seen");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreLogin(org.bukkit.event.player.AsyncPlayerPreLoginEvent event) {
        seen.refresh(event.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        write(event.getPlayer().getUniqueId(), event.getPlayer().getName());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        write(event.getPlayer().getUniqueId(), event.getPlayer().getName());
    }

    private void write(UUID player, String name) {
        java.time.Instant now = clock.instant();
        scheduler.async(() -> seen.seen(player, name, now));
    }
}
