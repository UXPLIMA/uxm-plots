package com.uxplima.plots.adapter.inbound;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Who is talking to the plot they are standing in rather than to the server.
 *
 * <p>Held in memory and nowhere else. A channel is a thing somebody is doing right now, and one that
 * survived a restart would be a player logging in and wondering why nobody can hear them. A restart puts
 * everybody back in the server's own chat, which is where somebody who has forgotten wants to be.
 *
 * <p>It follows the player rather than the plot. Somebody in plot chat who walks next door is talking to
 * the plot next door, which is what "the people standing here" means and what anybody would expect after
 * doing it once.
 *
 * <p>The listening half is a permission rather than a toggle. A member of staff reading every channel is
 * doing their job, and a job that has to be turned on is one that is off on the day it is needed.
 */
@NullMarked
public final class PlotChat {

    /** The node that reads every channel, which staff hold and nobody else does. */
    public static final String SPY = "uxmplots.chat.spy";

    /** Who has their chat pointed at the plot under them. */
    private final Set<UUID> talking = ConcurrentHashMap.newKeySet();

    /** Point somebody's chat at the plot they are standing in, or back at the server. */
    public boolean toggle(UUID player) {
        Objects.requireNonNull(player, "player");
        if (talking.remove(player)) {
            return false;
        }
        talking.add(player);
        return true;
    }

    /** Whether this player is talking to a plot. */
    public boolean isTalkingToAPlot(UUID player) {
        Objects.requireNonNull(player, "player");
        return talking.contains(player);
    }

    /** Stop pointing somebody's chat at a plot, which a quit does. */
    public void forget(UUID player) {
        Objects.requireNonNull(player, "player");
        talking.remove(player);
    }

    /**
     * Who should hear somebody talking, and which plot they are in.
     *
     * <p>Empty when they are not in plot chat, or not standing in a plot: a message nobody would hear is a
     * message that goes to the server as usual rather than into the ground. Somebody who walks off a plot
     * with their chat still pointed at one is talking to the server again, and gets no warning, because a
     * warning on every line would be worse than the surprise.
     *
     * @param standing the tracker that already knows who is where, which is a map and not a question for
     *     the server: this runs on the chat thread and must not ask a region anything
     */
    public Optional<PlotId> plotOf(UUID player, Standing standing) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(standing, "standing");
        return isTalkingToAPlot(player) ? standing.at(player) : Optional.empty();
    }

    /** Everybody standing in one plot, which is who hears a line said in it. */
    public Set<UUID> everybodyIn(PlotId plot, Standing standing) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(standing, "standing");
        Set<UUID> here = ConcurrentHashMap.newKeySet();
        for (Map.Entry<UUID, PlotId> who : standing.everyone().entrySet()) {
            if (who.getValue().equals(plot)) {
                here.add(who.getKey());
            }
        }
        return here;
    }

    /** How many people have their chat pointed at a plot, which the doctor reports. */
    public int count() {
        return talking.size();
    }
}
