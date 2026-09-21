package com.uxplima.plots.adapter.inbound;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.VisitRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Notices that somebody has been to a plot.
 *
 * <p>It runs on a timer rather than on a move event, and that is the point: a move fires several times a
 * second per player and a visit is a thing that happens once. The timer asks who is standing where, which
 * is a map the presence tracker already keeps, and writes down the ones who have stayed long enough.
 *
 * <p>Three rules keep the number worth reading. Somebody has to have stayed a while, so walking across a
 * corner is not a visit. The same player counts once per cooldown, so pacing in and out of a build does
 * nothing. And the owner and the people who build there are never counted, because a visit is somebody
 * coming to see it.
 */
@NullMarked
public final class VisitCounter {

    private final Standing presence;
    private final PlotRepository plots;
    private final VisitRepository visits;
    private final Supplier<PluginSettings.VisitRules> rules;
    private final Clock clock;

    public VisitCounter(
            Standing presence,
            PlotRepository plots,
            VisitRepository visits,
            Supplier<PluginSettings.VisitRules> rules,
            Clock clock) {
        this.presence = Objects.requireNonNull(presence, "presence");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.visits = Objects.requireNonNull(visits, "visits");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * One pass over everybody who is standing in a plot.
     *
     * <p>Runs on the async lane: it reads two maps and writes behind. Nothing here asks the server anything,
     * which is why it can.
     */
    public void sweep() {
        PluginSettings.VisitRules current = rules.get();
        Instant now = clock.instant();
        for (Map.Entry<UUID, PlotId> standing : presence.everyone().entrySet()) {
            UUID player = standing.getKey();
            PlotId plot = standing.getValue();
            if (!stayedLongEnough(player, plot, current) || !countsAsAVisit(player, plot, current, now)) {
                continue;
            }
            visits.record(plot, player, now);
        }
    }

    private boolean stayedLongEnough(UUID player, PlotId plot, PluginSettings.VisitRules current) {
        return presence.secondsIn(player, plot) >= current.countAfter().toSeconds();
    }

    /**
     * Whether this is a visit rather than the same person still standing there.
     *
     * <p>The owner and anybody trusted on the plot are never a visit: somebody coming to see a build is not
     * the same as somebody working on it, and counting the crew would make the number a measure of how busy
     * the builders were.
     */
    private boolean countsAsAVisit(UUID player, PlotId plot, PluginSettings.VisitRules current, Instant now) {
        Optional<Plot> held = plots.find(plot);
        if (held.isEmpty()) {
            return false;
        }
        Plot owned = held.get();
        if (owned.isOwner(player) || owned.isMember(player)) {
            return false;
        }
        Optional<Instant> last = visits.lastVisit(plot, player);
        return last.isEmpty() || Duration.between(last.get(), now).compareTo(current.countAgainAfter()) >= 0;
    }
}
