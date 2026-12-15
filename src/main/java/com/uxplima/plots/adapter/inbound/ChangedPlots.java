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

@NullMarked
public final class ChangedPlots {

    private final Set<PlotId> since = ConcurrentHashMap.newKeySet();
    private final BooleanSupplier wanted;

    public ChangedPlots(BooleanSupplier wanted) {
        this.wanted = Objects.requireNonNull(wanted, "wanted");
    }

    public void changed(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        if (wanted.getAsBoolean()) {
            since.add(plot);
        }
    }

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

    public int waiting() {
        return since.size();
    }

    public void forgetAll() {
        since.clear();
    }
}
