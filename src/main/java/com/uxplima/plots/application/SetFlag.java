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

@NullMarked
public final class SetFlag {

    private final PlotRepository plots;
    private final PlotWorlds worlds;

    private final BiPredicate<PlotId, PlotFlag> unlockedByLevel;

    public SetFlag(PlotRepository plots, PlotWorlds worlds, BiPredicate<PlotId, PlotFlag> unlockedByLevel) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.unlockedByLevel = Objects.requireNonNull(unlockedByLevel, "unlockedByLevel");
    }

    @NullMarked
    public sealed interface Outcome {

        record Set(Plot plot, PlotFlag flag, @Nullable Boolean value) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotAllowed(Plot plot) implements Outcome {}

        record Locked(Plot plot, PlotFlag flag) implements Outcome {}
    }

    public Outcome run(UUID actor, PlotId id, PlotFlag flag, @Nullable Boolean value) {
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
        if (world != null && world.isLocked(flag) && !unlockedByLevel.test(id, flag)) {
            return new Outcome.Locked(plot, flag);
        }
        Plot changed = plot.withFlag(flag, value);
        plots.save(changed);
        return new Outcome.Set(changed, flag, value);
    }
}
