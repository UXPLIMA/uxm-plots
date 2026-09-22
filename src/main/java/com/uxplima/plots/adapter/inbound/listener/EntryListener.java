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
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Arriving on a plot, however you arrive.
 *
 * <p><b>There is one rule and this is the only place that answers it.</b> A plot is closed by its
 * {@code entry} flag, by its visit policy, or by a ban, and all three of those were decided by the visit
 * command alone: a closed plot refused {@code /plot visit} and let anybody walk in over the wall, throw a
 * pearl over it, or eat a chorus fruit through it. A rule one command enforces is a rule with three ways
 * round it.
 *
 * <p>So a step, a teleport, a pearl and a chorus fruit are the same question asked four ways, and the
 * answer is here. A banned player cannot walk in; a closed plot is closed to walking.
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

    /**
     * A teleport lands in one step, so there is no block under them that did not change.
     *
     * <p>Every cause, and the two the brief names by hand are why: an ender pearl and a chorus fruit are
     * a wall hop with extra steps, and a rule that watched only the command would be a rule that watched
     * the one way in that already asked.
     */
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
        Plot going = flags.plotAt(to).orElse(null);
        if (going == null
                || flags.plotAt(from).map(plot -> plot.id().equals(going.id())).orElse(false)) {
            // Nobody's plot, or one they are already standing in. Somebody who was let in before the flag
            // was turned off is not thrown out by it: this stops people coming in, and walking about is
            // not coming in.
            return false;
        }
        if (mayBuild.here(player, to)) {
            // The owner, their crew, and whoever holds the bypass. A rule meant to keep strangers out
            // that locked the owner out of their own build would be the first thing anybody reported.
            return false;
        }
        // The flag and the policy, which are different refusals with the same answer: the flag is the
        // owner saying not yet, and the policy is the owner saying not you. A ban is inside the policy,
        // which is why a banned player cannot walk in either.
        return !flags.isOn(to, PlotFlag.ENTRY) || !going.admits(player.getUniqueId());
    }
}
