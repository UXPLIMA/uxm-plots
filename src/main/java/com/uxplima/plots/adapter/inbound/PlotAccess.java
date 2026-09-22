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

/**
 * The one answer to "may this player do that here".
 *
 * <p>Every listener asks it and none of them decides anything. That matters more than it looks: a
 * protection written once per event is a protection with a different rule in each of them, and the one that
 * is wrong is the one nobody tested. Here the rule is written once and each listener says only which grade
 * its event needs.
 *
 * <p>It reads from memory: the world catalogue is a map, the plot is a map, and the grade check is a set
 * lookup. So it is safe to call on the region thread that a block event arrives on, which is the only
 * thread it may be called on, because it reads where the player is.
 */
@NullMarked
public final class PlotAccess {

    /** The node that lets a member of staff work anywhere, which every server needs and no player has. */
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

    /** Why a player was refused, which is what decides the sentence they read. */
    public enum Reason {

        /** They may. Nothing is said. */
        ALLOWED,

        /** They were standing on a road, which belongs to nobody. */
        ROAD,

        /** The plot has no owner. */
        UNCLAIMED,

        /** Somebody owns it and they are not on the list. */
        NOT_TRUSTED,

        /** The owner has banned them. */
        BANNED,

        /**
         * The plot is entered in a contest that is being judged.
         *
         * <p>It refuses the owner as well, which is the point: an entrant repairing their build while
         * people vote on it is the oldest way to win a contest in this market.
         */
        BEING_JUDGED
    }

    /** What was decided, and about which plot when there was one. */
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

    /**
     * Whether {@code player} may do something needing {@code grade} at {@code location}.
     *
     * <p>A world that is not ours is always allowed: this plugin polices its own worlds and nothing else,
     * and a survival world that suddenly refused a block break because a plot plugin was installed would be
     * the worst kind of surprise.
     */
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
        // Before everything else about who may do what, because this one refuses the owner too. A frozen
        // entry is frozen for the person who built it above all.
        if (grade == TrustGrade.BUILD && freeze.isFrozen(id)) {
            return new Decision(Reason.BEING_JUDGED, plots.find(id), Optional.of(id));
        }
        // Before the unclaimed answer, because ground a contest handed out is unclaimed on purpose and
        // an entrant refused from the plot the contest gave them would be refused their own entry.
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
        // A tenancy grants building for as long as it runs, and it is worked out from the clock rather
        // than from a flag. When it runs out this answer simply stops being yes: the blocks stay exactly
        // where they are, and nothing anywhere resets, deletes or tidies anything.
        if (grade == TrustGrade.BUILD && renting.isRentedBy(player.getUniqueId(), id)) {
            return new Decision(Reason.ALLOWED, held, Optional.of(id));
        }
        // A session grants building and nothing else. Somebody invited for an hour may put blocks down;
        // they may not open the owner's chests or change their settings, and the grade is what says so.
        if (grade == TrustGrade.BUILD && sessions.admits(player.getUniqueId(), id)) {
            return new Decision(Reason.ALLOWED, held, Optional.of(id));
        }
        return new Decision(Reason.NOT_TRUSTED, held, Optional.of(id));
    }

    private static Decision allowed() {
        return new Decision(Reason.ALLOWED, Optional.empty(), Optional.empty());
    }
}
