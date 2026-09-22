package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.uxplima.plots.application.port.MergeRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.merge.Merged;

/** The merges in a list, one group per root the way the real one keeps them. */
final class FakeMergeRepository implements MergeRepository {

    private final List<Merged> held = new ArrayList<>();

    @Override
    public List<Merged> all() {
        return List.copyOf(held);
    }

    @Override
    public Optional<Merged> groupHolding(PlotId plot) {
        return held.stream().filter(group -> group.holds(plot)).findFirst();
    }

    @Override
    public void save(Merged merged) {
        Set<PlotId> touched = new LinkedHashSet<>(merged.members());
        held.removeIf(group -> group.members().stream().anyMatch(touched::contains));
        held.add(merged);
    }

    @Override
    public void remove(PlotId root) {
        held.removeIf(group -> group.root().equals(root));
    }

    /** How many groups are held, which the tests read. */
    int size() {
        return held.size();
    }
}
