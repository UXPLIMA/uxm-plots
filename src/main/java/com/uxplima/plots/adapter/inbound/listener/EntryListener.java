package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * A plot whose owner has closed it.
 *
 * <p>The {@code entry} flag is the one an owner reaches for when a build is not ready to be seen, and it
 * has to hold against walking as well as against a teleport: a plot that refuses a visit command and lets
 * anybody stroll in over the wall is a plot that is not closed.
 *
 * <p><b>It refuses the step rather than pushing anybody back.</b> Cancelling the move leaves the player
 * exactly where they were, which is outside; moving them somewhere is a teleport they did not ask for, and
 * every plugin that does it eventually puts somebody through a wall.
 *
 * <p><b>Whoever may build there may come in.</b> The owner and their crew are not visitors, and a flag
 * meant to keep strangers out that locked the owner out of their own build would be the first thing
 * anybody reported.
 *
 * <p>A move event fires several times a second per player, so the first thing this does is ask whether the
 * block under them even changed. Almost every event answers no and costs two comparisons.
 */
@NullMarked
public final class EntryListener implements Listener {

    /**
     * Whether somebody may build where they are going.
     *
     * <p>One question rather than the whole access rule, because that is the whole of what this listener
     * wants to know: an owner and their crew are not visitors, and everybody else is.
     */
    @FunctionalInterface
    public interface MayBuild {

        boolean here(Player player, Location at);
    }

    private final PlotFlagLookup flags;
    private final MayBuild mayBuild;

    public EntryListener(PlotFlagLookup flags, MayBuild mayBuild) {
        this.flags = Objects.requireNonNull(flags, "flags");
        this.mayBuild = Objects.requireNonNull(mayBuild, "mayBuild");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (stoppedAtTheWall(event.getPlayer(), event.getFrom(), event.getTo())) {
            event.setCancelled(true);
        }
    }

    /** A teleport lands in one step, so there is no block under them that did not change. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (stoppedAtTheWall(event.getPlayer(), event.getFrom(), event.getTo())) {
            event.setCancelled(true);
        }
    }

    /**
     * Whether this step takes somebody into a plot that is closed to them.
     *
     * <p>Only a step that changes the block. A move event fires several times a second for a player who
     * is standing still and looking around, and answering the whole question for each of those would be
     * this listener costing more than everything it guards.
     */
    private boolean stoppedAtTheWall(Player player, Location from, @Nullable Location to) {
        if (to == null
                || (from.getBlockX() == to.getBlockX()
                        && from.getBlockZ() == to.getBlockZ()
                        && from.getBlockY() == to.getBlockY())) {
            return false;
        }
        if (flags.isOn(to, PlotFlag.ENTRY)) {
            return false;
        }
        PlotId closed = flags.plotAt(to).map(plot -> plot.id()).orElse(null);
        if (closed == null
                || flags.plotAt(from).map(plot -> plot.id().equals(closed)).orElse(false)) {
            // Already inside it. Somebody who was let in before the flag was turned off is not thrown
            // out by it: the flag stops people coming in, and walking about is not coming in.
            return false;
        }
        return !mayBuild.here(player, to);
    }
}
