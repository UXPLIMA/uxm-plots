package com.uxplima.plots.domain.merge;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import com.uxplima.plots.domain.PlotId;

public record Merged(PlotId root, Set<PlotId> members) {

    public Merged {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(members, "members");
        if (!members.contains(root)) {
            throw new IllegalArgumentException("the root of a merge has to be one of its plots");
        }
        if (members.size() < 2) {
            throw new IllegalArgumentException("a merge of one plot is a plot");
        }
        members = Set.copyOf(new LinkedHashSet<>(members));
    }

    public boolean holds(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return members.contains(plot);
    }

    public int size() {
        return members.size();
    }

    public Merged with(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        Set<PlotId> grown = new LinkedHashSet<>(members);
        grown.add(plot);
        return new Merged(root, grown);
    }
}
