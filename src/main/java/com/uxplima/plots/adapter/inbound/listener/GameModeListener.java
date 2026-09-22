package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;

import com.uxplima.plots.adapter.inbound.GameModes;
import org.jspecify.annotations.NullMarked;

/**
 * The two moments somebody can arrive in a world.
 *
 * <p>A join and a world change, and nothing else. A teleport inside one world cannot change which world
 * somebody is in, and a plugin that also listened to every teleport would be asking the same question a
 * hundred times a minute for an answer that cannot have changed.
 *
 * <p>Both run on the thread the event is fired on, which is the region ticking the player, and that is
 * where a game mode may be set. Nothing here hops a lane, because nothing here reads a file or a database:
 * the worlds are a snapshot in memory.
 */
@NullMarked
public final class GameModeListener implements Listener {

    private final GameModes modes;

    public GameModeListener(GameModes modes) {
        this.modes = Objects.requireNonNull(modes, "modes");
    }

    /** Somebody logging in, who came from nowhere this server knows about. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        modes.arrived(event.getPlayer(), null);
    }

    /** Somebody walking or teleporting out of one world and into another. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        modes.arrived(event.getPlayer(), event.getFrom().getName());
    }
}
