package com.uxplima.plots.domain;

import java.util.Objects;
import java.util.Optional;
import java.util.function.BiPredicate;

import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotFlags {

    private PlotFlags() {}

    public static boolean valueOf(
            PlotFlag flag, Optional<Plot> plot, PlotWorldSpec world, BiPredicate<PlotId, PlotFlag> unlockedByLevel) {
        Objects.requireNonNull(flag, "flag");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(unlockedByLevel, "unlockedByLevel");
        if (world.isLocked(flag)
                && !plot.map(held -> unlockedByLevel.test(held.id(), flag)).orElse(false)) {
            return world.defaultFor(flag);
        }
        return plot.flatMap(held -> held.flag(flag)).orElseGet(() -> world.defaultFor(flag));
    }
}
