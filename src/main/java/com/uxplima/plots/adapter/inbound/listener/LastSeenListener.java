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

/**
 * Writes down that a player was here, for every server of the network to read.
 *
 * <p>Monitor priority, so the join is written after the expiry has read how long they were away.
 */
public final class LastSeenListener implements Listener {

    private final SqlLastSeen seen;
    private final Scheduler scheduler;
    private final Clock clock;

    public LastSeenListener(SqlLastSeen seen, Scheduler scheduler, Clock clock) {
        this.seen = Objects.requireNonNull(seen, "seen");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Their row, read fresh before anything asks how long they were away. Pre-login runs off the main thread, and the
     * expiry reads there at a later priority.
     */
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
