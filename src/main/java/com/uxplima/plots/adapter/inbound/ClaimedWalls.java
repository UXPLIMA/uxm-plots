package com.uxplima.plots.adapter.inbound;

import java.util.Objects;

import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.adapter.outbound.work.PlotWorkQueue;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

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

    public void claimed(PlotId plot) {
        repaint(plot, true);
    }

    public void released(PlotId plot) {
        repaint(plot, false);
    }

    private void repaint(PlotId plot, boolean claimed) {
        Objects.requireNonNull(plot, "plot");
        worlds.find(plot.world())
                .ifPresent(world -> operations.markClaimed(plot, world, claimed, done -> tellIfItStopped(plot, done)));
    }

    private void tellIfItStopped(PlotId plot, PlotWorkQueue.Outcome done) {
        if (!done.finished()) {
            logger.warn("event=wall_mark_unfinished plot={} changed={}", plot, done.blocksChanged());
        }
    }
}
