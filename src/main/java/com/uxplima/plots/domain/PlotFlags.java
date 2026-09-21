package com.uxplima.plots.domain;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;

/**
 * What a flag is, here, right now.
 *
 * <p>Three layers and the nearest one wins: what the plot's owner said, what the world says, and what the
 * flag ships as. Only what somebody disagreed with is stored, at either level, which is what lets an
 * operator change a world default and have it reach every plot that never had an opinion.
 *
 * <p>A locked flag is the one exception, and it goes the other way: a world that locks a flag answers with
 * its own value whatever the plot says. That is how an operator keeps a rule the whole world has to follow
 * without having to trust that nobody has already turned it off.
 */
@NullMarked
public final class PlotFlags {

    private PlotFlags() {}

    /** What {@code flag} is on {@code plot} in {@code world}. An absent plot is an unclaimed one. */
    public static boolean valueOf(PlotFlag flag, Optional<Plot> plot, PlotWorldSpec world) {
        Objects.requireNonNull(flag, "flag");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(world, "world");
        if (world.isLocked(flag)) {
            return world.defaultFor(flag);
        }
        return plot.flatMap(held -> held.flag(flag)).orElseGet(() -> world.defaultFor(flag));
    }
}
