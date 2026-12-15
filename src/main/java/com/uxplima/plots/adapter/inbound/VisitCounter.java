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
