package com.uxplima.plots.domain.merge;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import com.uxplima.plots.domain.PlotId;

/**
 * Several plots held as one.
 *
 * <p>One of them is the root and the rest point at it. <b>Everything anybody ever asks about a merged plot
 * is answered by the root</b>: who owns it, who may build on it, what its flags say, what it sounds like,
 * what it is called. Half a merged plot with its own flags is not a merged plot, it is two plots with the
 * wall knocked down, and every competitor in this market has shipped that at least once: a visitor who can
 * break blocks in one half and not the other.
 *
 * <p>The root is the plot the owner was standing on when they first merged, and it never changes while the
 * group exists. Something has to be the root, the choice is arbitrary, and an arbitrary choice that moves
 * is worse than one that does not: the id is what every snapshot, contest record and vote was written
 * against.
 *
 * @param root the plot everything about this group is written on
 * @param members every plot in the group, the root included
 */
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

    /** Whether this group holds a plot. */
    public boolean holds(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return members.contains(plot);
    }

    /** How many plots are in it, which is what a limit counts and what a panel says. */
    public int size() {
        return members.size();
    }

    /** The same group with one more plot in it. */
    public Merged with(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        Set<PlotId> grown = new LinkedHashSet<>(members);
        grown.add(plot);
        return new Merged(root, grown);
    }
}
