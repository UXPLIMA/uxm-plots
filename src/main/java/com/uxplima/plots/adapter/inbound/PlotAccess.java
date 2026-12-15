package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.BuildSessions;
import com.uxplima.plots.application.RentPlot;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotAccess {

    public static final String BYPASS = "uxmplots.bypass";

    private final PlotLocations where;
    private final PlotRepository plots;
    private final Supplier<PluginSettings.Protection> settings;
    private final BuildSessions sessions;
    private final ContestFreeze freeze;
    private final ContestGround ground;
    private final RentPlot renting;

    public PlotAccess(
            PlotLocations where,
            PlotRepository plots,
            Supplier<PluginSettings.Protection> settings,
            BuildSessions sessions,
            ContestFreeze freeze,
            ContestGround ground,
            RentPlot renting) {
        this.where = Objects.requireNonNull(where, "where");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.freeze = Objects.requireNonNull(freeze, "freeze");
        this.ground = Objects.requireNonNull(ground, "ground");
        this.renting = Objects.requireNonNull(renting, "renting");
    }

    public enum Reason {
        ALLOWED,

        ROAD,

        UNCLAIMED,

        NOT_TRUSTED,

        BANNED,

        BEING_JUDGED
    }

    @NullMarked
    public record Decision(Reason reason, Optional<Plot> plot, Optional<PlotId> id) {

        public Decision {
            Objects.requireNonNull(reason, "reason");
            Objects.requireNonNull(plot, "plot");
            Objects.requireNonNull(id, "id");
        }

        public boolean allowed() {
            return reason == Reason.ALLOWED;
        }

        public boolean refused() {
            return !allowed();
        }
    }

    public Decision decide(Player player, Location location, TrustGrade grade) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(location, "location");
        Objects.requireNonNull(grade, "grade");

        PlotLocations.Where standing = where.at(location);
        if (standing instanceof PlotLocations.Where.NotAPlotWorld) {
            return allowed();
        }
        if (player.hasPermission(BYPASS)) {
            return allowed();
        }
        if (standing instanceof PlotLocations.Where.OnARoad) {
            return settings.get().buildOnRoads()
                    ? allowed()
                    : new Decision(Reason.ROAD, Optional.empty(), Optional.empty());
        }
        PlotId id = ((PlotLocations.Where.InAPlot) standing).plot();
        if (grade == TrustGrade.BUILD && freeze.isFrozen(id)) {
            return new Decision(Reason.BEING_JUDGED, plots.find(id), Optional.of(id));
        }
        if (grade == TrustGrade.BUILD && ground.admits(player.getUniqueId(), id)) {
            return new Decision(Reason.ALLOWED, plots.find(id), Optional.of(id));
        }
        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return settings.get().buildOnUnclaimed()
                    ? allowed()
                    : new Decision(Reason.UNCLAIMED, Optional.empty(), Optional.of(id));
        }
        Plot plot = held.get();
        if (plot.isBanned(player.getUniqueId())) {
            return new Decision(Reason.BANNED, held, Optional.of(id));
        }
        if (plot.may(player.getUniqueId(), grade)) {
            return new Decision(Reason.ALLOWED, held, Optional.of(id));
        }
        if (grade == TrustGrade.BUILD && renting.isRentedBy(player.getUniqueId(), id)) {
            return new Decision(Reason.ALLOWED, held, Optional.of(id));
        }
        if (grade == TrustGrade.BUILD && sessions.admits(player.getUniqueId(), id)) {
            return new Decision(Reason.ALLOWED, held, Optional.of(id));
        }
        return new Decision(Reason.NOT_TRUSTED, held, Optional.of(id));
    }

    private static Decision allowed() {
        return new Decision(Reason.ALLOWED, Optional.empty(), Optional.empty());
    }
}
