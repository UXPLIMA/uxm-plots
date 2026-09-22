package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.snapshot.PlotSnapshots;
import com.uxplima.plots.application.AbandonPlot;
import com.uxplima.plots.application.InactivePlots;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.expiry.Dormancy;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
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
 *
 * <p><b>The timer is not the only way in, and it is the one that is off.</b> Requirement seventy eight
 * ships the automatic release turned off and says the marked plot is a decision somebody makes, so the
 * path a member of staff takes is the one that runs on nearly every server. It is the same path: the same
 * picture, taken first, and the same abandon once the picture is written. Written twice, the two would
 * drift, and what drifts is whichever half somebody forgot on the day.
 */
@NullMarked
public final class PlotRelease {

    private final InactivePlots inactive;
    private final AbandonPlot abandon;
    private final PlotSnapshots snapshots;
    private final PlotWorlds worlds;
    private final ClaimedWalls walls;
    private final Supplier<Dormancy> rules;
    private final Messages messages;
    private final Logger logger;

    public PlotRelease(
            InactivePlots inactive,
            AbandonPlot abandon,
            PlotSnapshots snapshots,
            PlotWorlds worlds,
            ClaimedWalls walls,
            Supplier<Dormancy> rules,
            Messages messages,
            Logger logger) {
        this.inactive = Objects.requireNonNull(inactive, "inactive");
        this.abandon = Objects.requireNonNull(abandon, "abandon");
        this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.walls = Objects.requireNonNull(walls, "walls");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.messages = Objects.requireNonNull(messages, "messages");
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
            release(dormant, world.get(), outcome -> {}, () -> {}, () -> {});
        }
    }

    /**
     * Release one marked plot because a member of staff decided to, whatever the switch says.
     *
     * <p>The switch is not asked here and that is the point of it. It says whether the plugin releases on
     * its own; requirement seventy eight says a marked plot is somebody's decision, and this is somebody
     * deciding. A bench that could only act on a server with the automatic release turned on would be a
     * bench for the servers that do not need one.
     *
     * <p>Runs on whichever lane the caller is on, which is the async one: it reads the world list and then
     * writes to every store the abandon touches.
     */
    public void byHand(Player staff, InactivePlots.Dormant dormant) {
        Objects.requireNonNull(staff, "staff");
        Objects.requireNonNull(dormant, "dormant");
        Optional<PlotWorldSpec> world = worlds.find(dormant.plot().id().world());
        if (world.isEmpty()) {
            messages.send(
                    staff,
                    Keys.ADMIN_INACTIVE_RELEASE_FAILED,
                    Text.placeholder("plot", dormant.plot().id().toString()));
            return;
        }
        // The picture runs on the regions and the write on the async lane, so the reply comes from inside
        // the release rather than from here: a line saying it is done, sent before it is done, is a line
        // that lies on exactly the run where the picture could not be written.
        String plot = dormant.plot().id().toString();
        release(
                dormant,
                world.get(),
                outcome -> messages.send(
                        staff,
                        outcome instanceof AbandonPlot.Outcome.Abandoned
                                ? Keys.ADMIN_INACTIVE_RELEASED
                                : Keys.ADMIN_INACTIVE_RELEASE_FAILED,
                        Text.placeholder("plot", plot)),
                () -> messages.send(staff, Keys.ADMIN_INACTIVE_CAME_BACK, Text.placeholder("plot", plot)),
                () -> messages.send(staff, Keys.ADMIN_INACTIVE_RELEASE_FAILED, Text.placeholder("plot", plot)));
    }

    /**
     * Photograph it, and take it back only once the picture is written.
     *
     * <p>The owner is read before the abandon rather than from the outcome, because the abandon is what
     * makes them a former owner and the line an operator reads has to name who it was.
     */
    private void release(
            InactivePlots.Dormant dormant,
            PlotWorldSpec world,
            Consumer<AbandonPlot.Outcome> told,
            Runnable cameBack,
            Runnable unphotographed) {
        UUID owner = dormant.plot().owner();
        snapshots.takeQuietly(
                dormant.plot().id(),
                world,
                () -> {
                    // Asked again now, after the picture and just before the plot goes, because the list this
                    // came from was drawn earlier. An owner who logged back in in between keeps their plot.
                    if (inactive.stillExpired(dormant.plot().id())
                            .filter(now -> now.plot().isOwner(owner))
                            .isEmpty()) {
                        logger.info(
                                "event=plot_release_refused plot={} owner={} because=came_back",
                                dormant.plot().id(),
                                owner);
                        cameBack.run();
                        return;
                    }
                    AbandonPlot.Outcome outcome =
                            abandon.run(owner, dormant.plot().id());
                    told.accept(outcome);
                    written(dormant, owner, outcome);
                },
                unphotographed);
    }

    /** Say in the console what came of taking it, and repaint the wall when it went. */
    private void written(InactivePlots.Dormant dormant, UUID owner, AbandonPlot.Outcome outcome) {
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
    }
}
