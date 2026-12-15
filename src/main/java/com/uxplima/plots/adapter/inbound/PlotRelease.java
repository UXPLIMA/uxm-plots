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
