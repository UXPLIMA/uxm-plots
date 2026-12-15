package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ScheduledSnapshots {

    @FunctionalInterface
    public interface Photographer {
        void take(PlotId plot, PlotWorldSpec world);
    }

    private final ChangedPlots changed;
    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final Photographer photographer;
    private final Supplier<PluginSettings.Scheduled> rules;

    public ScheduledSnapshots(
            ChangedPlots changed,
            PlotRepository plots,
            PlotWorlds worlds,
            Photographer photographer,
            Supplier<PluginSettings.Scheduled> rules) {
        this.changed = Objects.requireNonNull(changed, "changed");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.photographer = Objects.requireNonNull(photographer, "photographer");
        this.rules = Objects.requireNonNull(rules, "rules");
    }

    public int sweep() {
        PluginSettings.Scheduled asked = rules.get();
        if (!asked.on()) {
            changed.forgetAll();
            return 0;
        }
        java.util.Set<PlotId> builds = new java.util.LinkedHashSet<>();
        for (PlotId square : changed.take(asked.perSweep())) {
            plots.find(square).map(com.uxplima.plots.domain.Plot::id).ifPresent(builds::add);
        }
        int started = 0;
        for (PlotId build : builds) {
            if (photograph(build)) {
                started++;
            }
        }
        return started;
    }

    private boolean photograph(PlotId plot) {
        if (plots.find(plot).isEmpty()) {
            return false;
        }
        Optional<PlotWorldSpec> world = worlds.find(plot.world());
        if (world.isEmpty()) {
            return false;
        }
        photographer.take(plot, world.get());
        return true;
    }
}
