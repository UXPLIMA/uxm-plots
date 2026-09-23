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

/**
 * The timer that photographs plots by itself.
 *
 * <p>The third of the three ways a picture is taken. The owner takes one, the plugin takes one before it
 * writes over a plot, and this takes one because somebody has been building and nobody thought to ask.
 * The one it saves is the player who logged off happy on Tuesday and came back on Thursday to a plot
 * somebody with build rights had changed their mind about.
 *
 * <p><b>Only the plots somebody has built on since the last picture.</b> A sweep over every plot would read
 * every block of every one of them on a timer and write files byte for byte the same as the ones before
 * them: the whole server's disk and the whole server's ticks, for nothing. What was built on is a set a
 * block listener fills, and taking a plot out of it is what makes a picture happen once.
 *
 * <p><b>Only claimed plots.</b> Ground nobody holds is ground the generator can make again, and a picture
 * of it is a file nobody will ever read.
 *
 * <p>Off until an operator writes a period, which is every server until they do.
 */
@NullMarked
public final class ScheduledSnapshots {

    /**
     * Take a picture of one plot, quietly.
     *
     * <p>A seam rather than the snapshot runner itself. Deciding which plots are worth photographing has
     * nothing to do with how a picture is written, and a sweep that knew would be one nobody can test
     * without a folder on a disk.
     */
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

    /**
     * Photograph what has been built on, up to the operator's number.
     *
     * <p>Runs on the async lane. A server where nothing was built since the last sweep does one read of an
     * empty set and stops, which is why this can run often enough to be useful without being a cost.
     *
     * @return how many pictures were started, which the doctor reports and a test reads
     */
    public int sweep() {
        PluginSettings.Scheduled asked = rules.get();
        if (!asked.on()) {
            // An operator who switched it off between sweeps leaves a set nobody will ever drain.
            changed.forgetAll();
            return 0;
        }
        // Each build once. A picture of a plot is the whole of its build, so two squares of one merge built on in
        // the same few minutes were two pictures of the same thing, and each took a place under the cap.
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

    /** One plot, if it is still somebody's and its world is still ours. */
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
