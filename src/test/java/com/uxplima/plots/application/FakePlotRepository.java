package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;

/**
 * A repository in a map.
 *
 * <p>Hand written rather than mocked: a fake that behaves says more about a rule than three stubbed calls
 * do, and it is the same object every use case test above needs.
 */
final class FakePlotRepository implements PlotRepository {

    private final Map<PlotId, Plot> rows = new LinkedHashMap<>();

    /** How many times something was written, so a test can prove a refusal wrote nothing. */
    int writes;

    /** How many times something was deleted. */
    int deletes;

    /** Squares merged into a root, which answer with the root's plot as the merged view does. */
    private final Map<PlotId, PlotId> merged = new LinkedHashMap<>();

    /** Hold {@code member} as part of the build whose root is {@code root}. */
    void merge(PlotId member, PlotId root) {
        merged.put(member, root);
    }

    @Override
    public Optional<Plot> find(PlotId id) {
        return Optional.ofNullable(rows.get(merged.getOrDefault(id, id)));
    }

    @Override
    public java.util.List<com.uxplima.plots.domain.Plot> named(String name) {

        return java.util.List.of();
    }

    @Override
    public List<Plot> all() {
        return List.copyOf(rows.values());
    }

    @Override
    public List<Plot> ownedBy(UUID owner) {
        List<Plot> found = new ArrayList<>();
        for (Plot plot : rows.values()) {
            if (plot.isOwner(owner)) {
                found.add(plot);
            }
        }
        found.sort(Comparator.comparing(Plot::claimedAt));
        return List.copyOf(found);
    }

    @Override
    public int countIn(UUID owner, String world) {
        return (int) rows.values().stream()
                .filter(plot -> plot.isOwner(owner) && plot.id().world().equals(world))
                .count();
    }

    @Override
    public int countEverywhere(UUID owner) {
        return (int) rows.values().stream().filter(plot -> plot.isOwner(owner)).count();
    }

    @Override
    public void save(Plot plot) {
        writes++;
        rows.put(plot.id(), plot);
    }

    @Override
    public void delete(PlotId id) {
        deletes++;
        rows.remove(id);
    }

    /** Put a plot in without counting it as a write, so a test can set a scene. */
    void given(Plot plot) {
        rows.put(plot.id(), plot);
    }
}
