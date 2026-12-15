package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;

import com.uxplima.plots.adapter.inbound.GameModes;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class GameModeListener implements Listener {

    private final GameModes modes;

    public GameModeListener(GameModes modes) {
        this.modes = Objects.requireNonNull(modes, "modes");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        modes.arrived(event.getPlayer(), null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        modes.arrived(event.getPlayer(), event.getFrom().getName());
    }
}
