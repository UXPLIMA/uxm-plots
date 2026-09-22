package com.uxplima.plots.adapter.inbound;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Which plots somebody has built on since the last sweep looked.
 *
 * <p>This exists so that the timer that photographs plots photographs something worth photographing. A
 * sweep over every plot on the server would read every block of every one of them on a timer and write
 * files byte for byte the same as the ones before them. What that costs is the whole server's disk and the
 * whole server's ticks; what it buys is nothing at all.
 *
 * <p><b>Nothing is remembered while the timer is off.</b> An operator who wants none of this pays no
 * memory for it, and a set that grew for weeks with nobody draining it would be the plugin leaking on a
 * server that had asked for nothing.
 *
 * <p>A set and not a count. The same plot built on four hundred times between sweeps is one picture, and
 * the whole point of the set is that it cannot say otherwise.
 *
 * <p>Written from whichever region a block event arrived on and drained from the timer, so it is a
 * concurrent set. Adding one is a hash and a compare, which is what a block event can afford.
 */
@NullMarked
public final class ChangedPlots {

    private final Set<PlotId> since = ConcurrentHashMap.newKeySet();
    private final BooleanSupplier wanted;

    /**
     * @param wanted whether the timer that drains this is switched on at all
     */
    public ChangedPlots(BooleanSupplier wanted) {
        this.wanted = Objects.requireNonNull(wanted, "wanted");
    }

    /** Somebody changed a block on this plot. */
    public void changed(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        if (wanted.getAsBoolean()) {
            since.add(plot);
        }
    }

    /**
     * Take up to {@code many} of them, and forget those.
     *
     * <p>The rest stay for the next sweep rather than all arriving at once. A server where two hundred
     * plots were built on in ten minutes would otherwise queue two hundred full plot reads together, and
     * the queue holding them back under load is a brake rather than a plan.
     */
    public List<PlotId> take(int many) {
        List<PlotId> taken = new ArrayList<>();
        if (many < 1) {
            return List.of();
        }
        Iterator<PlotId> waiting = since.iterator();
        while (waiting.hasNext() && taken.size() < many) {
            taken.add(waiting.next());
            waiting.remove();
        }
        return List.copyOf(taken);
    }

    /** How many are waiting, which the doctor reports and a test reads. */
    public int waiting() {
        return since.size();
    }

    /** Let go of everything, which a reload that switched the timer off does. */
    public void forgetAll() {
        since.clear();
    }
}
