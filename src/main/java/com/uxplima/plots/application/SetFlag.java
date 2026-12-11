package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;
import java.util.function.BiPredicate;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Throwing a switch on a plot.
 *
 * <p>Setting a flag back to nothing is a first class outcome rather than a second command. A plot that
 * holds no opinion follows its world, so an operator who changes a world default reaches every plot that
 * never disagreed with it, and an owner who wants to stop disagreeing says so once.
 *
 * <p>A world may lock a flag. That is refused out loud rather than accepted and ignored: an owner who set
 * a flag and watched nothing change would report the plugin as broken, and they would be right.
 */
@NullMarked
public final class SetFlag {

    private final PlotRepository plots;
    private final PlotWorlds worlds;

    /** Whether this plot's own level has earned a flag its world otherwise keeps shut. */
    private final BiPredicate<PlotId, PlotFlag> unlockedByLevel;

    public SetFlag(PlotRepository plots, PlotWorlds worlds, BiPredicate<PlotId, PlotFlag> unlockedByLevel) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.unlockedByLevel = Objects.requireNonNull(unlockedByLevel, "unlockedByLevel");
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** The flag is set, or back to the world's own value when {@code value} is null. */
        record Set(Plot plot, PlotFlag flag, @Nullable Boolean value) implements Outcome {}

        /** Nobody owns this plot. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** The player asking may not change the plot's settings. */
        record NotAllowed(Plot plot) implements Outcome {}

        /** This world does not let a plot change that one. */
        record Locked(Plot plot, PlotFlag flag) implements Outcome {}
    }

    /** Set {@code flag} on {@code id}, or clear it when {@code value} is null. */
    public Outcome run(UUID actor, PlotId id, PlotFlag flag, @Nullable Boolean value) {
        // Under the plot's lock, so two changes to one plot in the same moment cannot both read it
        // before either writes and the second write the first one away.
        return plots.locked(Objects.requireNonNull(id, "id"), () -> runHeld(actor, id, flag, value));
    }

    private Outcome runHeld(UUID actor, PlotId id, PlotFlag flag, @Nullable Boolean value) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(flag, "flag");

        var held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        if (!plot.may(actor, TrustGrade.SETTINGS)) {
            return new Outcome.NotAllowed(plot);
        }
        PlotWorldSpec world = worlds.find(id.world()).orElse(null);
        // A world locks a flag because most plots should not have it. A level is the operator saying that
        // a plot which has earned its way up may, which is why this is asked of the plot and not of the
        // person standing on it: the right belongs to the build.
        if (world != null && world.isLocked(flag) && !unlockedByLevel.test(id, flag)) {
            return new Outcome.Locked(plot, flag);
        }
        Plot changed = plot.withFlag(flag, value);
        plots.save(changed);
        return new Outcome.Set(changed, flag, value);
    }
}
