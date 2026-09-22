package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import com.uxplima.plots.adapter.outbound.snapshot.PlotSnapshots;
import com.uxplima.plots.application.AbandonPlot;
import com.uxplima.plots.application.InactivePlots;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.expiry.Dormancy;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * Taking back the plots of owners who have stopped coming, when the operator has asked for it.
 *
 * <p>A picture is always taken first, whatever the setting says, and the plot is only taken back once that
 * picture is on the disk. That order is the whole of what makes an automatic release something an operator
 * can turn on: a build that could not be photographed is a build that is not taken back, and one that was
 * can be put back by hand the day somebody comes home.
 *
 * <p>Nothing here decides whether a plot has expired. It asks, on a timer, and the answer is the clock and
 * when the owner was last seen. So a server that was down for a fortnight releases what it should on the
 * first sweep after it comes back, with nothing having had to run while it was off.
 */
@NullMarked
public final class PlotRelease {

    private final InactivePlots inactive;
    private final AbandonPlot abandon;
    private final PlotSnapshots snapshots;
    private final PlotWorlds worlds;
    private final ClaimedWalls walls;
    private final Supplier<Dormancy> rules;
    private final Logger logger;

    public PlotRelease(
            InactivePlots inactive,
            AbandonPlot abandon,
            PlotSnapshots snapshots,
            PlotWorlds worlds,
            ClaimedWalls walls,
            Supplier<Dormancy> rules,
            Logger logger) {
        this.inactive = Objects.requireNonNull(inactive, "inactive");
        this.abandon = Objects.requireNonNull(abandon, "abandon");
        this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.walls = Objects.requireNonNull(walls, "walls");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * Look at every expired plot and take back whatever the operator has asked to be taken back.
     *
     * <p>Runs on the async lane. A server that expires nothing does one map walk and stops, which is why
     * this can be asked about often enough to be useful without being a cost.
     */
    public void sweep() {
        if (!rules.get().releaseAutomatically()) {
            return;
        }
        for (InactivePlots.Dormant dormant : inactive.expired()) {
            Optional<PlotWorldSpec> world = worlds.find(dormant.plot().id().world());
            if (world.isEmpty()) {
                continue;
            }
            release(dormant, world.get());
        }
    }

    /**
     * Photograph it, and take it back only once the picture is written.
     *
     * <p>The owner is read before the abandon rather than from the outcome, because the abandon is what
     * makes them a former owner and the line an operator reads has to name who it was.
     */
    private void release(InactivePlots.Dormant dormant, PlotWorldSpec world) {
        java.util.UUID owner = dormant.plot().owner();
        snapshots.takeQuietly(dormant.plot().id(), world, () -> {
            AbandonPlot.Outcome outcome = abandon.run(owner, dormant.plot().id());
            if (outcome instanceof AbandonPlot.Outcome.Abandoned) {
                walls.released(dormant.plot().id());
                logger.info(
                        "event=plot_released plot={} owner={} last_seen={}",
                        dormant.plot().id(),
                        owner,
                        dormant.lastSeen());
                return;
            }
            logger.warn(
                    "event=plot_release_refused plot={} owner={} because={}",
                    dormant.plot().id(),
                    owner,
                    outcome.getClass().getSimpleName());
        });
    }
}
