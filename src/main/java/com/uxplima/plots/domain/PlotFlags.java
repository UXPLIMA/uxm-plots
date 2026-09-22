package com.uxplima.plots.domain;

import java.util.Objects;
import java.util.Optional;
import java.util.function.BiPredicate;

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
 *
 * <p><b>And a level can open that lock for one plot.</b> Requirement fourteen and requirement seventy five
 * meet here and only one of them used to be read. {@code SetFlag} let a plot that had earned the unlock
 * write the flag, saved it, and told the owner it was done; this answered with the world's value anyway,
 * because it did not know levels existed. The flag was stored, shown as set in the panel, and did nothing
 * at all: the protection layer, the chat, the entry rule and the hologram all ask here.
 *
 * <p>So the question is asked rather than assumed, and it is asked of every caller. There is no overload
 * that leaves it out. A reader that did not know about levels would be a reader that silently disagrees
 * with the one that wrote the value, and six different places in this plugin read a flag.
 */
@NullMarked
public final class PlotFlags {

    private PlotFlags() {}

    /**
     * What {@code flag} is on {@code plot} in {@code world}. An absent plot is an unclaimed one.
     *
     * @param unlockedByLevel whether this plot has earned the right to hold its own value for a flag the
     *     world locks. Asked only when the world locks it, so a server with no levels pays nothing
     */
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
