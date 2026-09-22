package com.uxplima.plots.adapter.inbound;

import java.util.Objects;

import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.adapter.outbound.work.PlotWorkQueue;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * The one block on top of a plot's wall, which is how a server reads at a glance what is free.
 *
 * <p>It is the oldest signal this kind of server has. Somebody walks a road, sees a line of walls in one
 * colour and one in another, and knows where to stand before they type anything. A world where every wall
 * is the same colour is a world where finding a free plot means walking into each one and reading a sign.
 *
 * <p><b>The operation existed and nothing called it.</b> {@code PlotOperations.markClaimed} was written
 * with a comment saying a claim runs it, and no claim ever did: every wall on every server this plugin has
 * run stayed the colour the generator laid down. There is no error for that and nothing in a log, which is
 * the same silence a switch nothing reads makes.
 *
 * <p>Both directions go through here rather than through the two adapters that change hands, because the
 * colour a wall gets is one decision and a claim and a release are the same decision read backwards.
 *
 * <p>It repaints the top course and nothing else: a few hundred blocks on a plot of half a million, which
 * is what keeps taking a plot from being a chunk rewrite.
 */
@NullMarked
public final class ClaimedWalls {

    private final PlotWorlds worlds;
    private final PlotOperations operations;
    private final Logger logger;

    public ClaimedWalls(PlotWorlds worlds, PlotOperations operations, Logger logger) {
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Somebody now holds this plot. */
    public void claimed(PlotId plot) {
        repaint(plot, true);
    }

    /** Nobody holds this plot any more. */
    public void released(PlotId plot) {
        repaint(plot, false);
    }

    /**
     * Put the top course in the colour the plot's state calls for.
     *
     * <p>A world this plugin no longer knows is left alone rather than logged. An operator who removed a
     * world while a plot in it was being given back does not need a line about a wall.
     */
    private void repaint(PlotId plot, boolean claimed) {
        Objects.requireNonNull(plot, "plot");
        worlds.find(plot.world())
                .ifPresent(world -> operations.markClaimed(plot, world, claimed, done -> tellIfItStopped(plot, done)));
    }

    /**
     * Say so when the repaint did not finish.
     *
     * <p>Silence is what made this worth writing. A wall that quietly keeps the wrong colour is a plot
     * everybody walks past because it looks taken, or one everybody walks into because it looks free, and
     * neither reads as a defect from inside the game.
     */
    private void tellIfItStopped(PlotId plot, PlotWorkQueue.Outcome done) {
        if (!done.finished()) {
            logger.warn("event=wall_mark_unfinished plot={} changed={}", plot, done.blocksChanged());
        }
    }
}
