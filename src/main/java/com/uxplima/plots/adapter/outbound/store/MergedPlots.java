package com.uxplima.plots.adapter.outbound.store;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.MergeRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.merge.Merged;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class MergedPlots implements PlotRepository {

    private final PlotRepository plots;
    private final MergeRepository merges;

    public MergedPlots(PlotRepository plots, MergeRepository merges) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.merges = Objects.requireNonNull(merges, "merges");
    }

    public PlotId rootOf(PlotId id) {
        Objects.requireNonNull(id, "id");
        return merges.groupHolding(id).map(Merged::root).orElse(id);
    }

    @Override
    public Optional<Plot> find(PlotId id) {
        Objects.requireNonNull(id, "id");
        return plots.find(rootOf(id));
    }

    @Override
    public List<Plot> named(String name) {
        Objects.requireNonNull(name, "name");
        List<Plot> roots = new ArrayList<>();
        for (Plot plot : plots.named(name)) {
            Plot root = plots.find(rootOf(plot.id())).orElse(plot);
            if (!roots.contains(root)) {
                roots.add(root);
            }
        }
        return List.copyOf(roots);
    }

    @Override
    public List<Plot> all() {
        List<Plot> roots = new ArrayList<>();
        for (Plot plot : plots.all()) {
            if (rootOf(plot.id()).equals(plot.id())) {
                roots.add(plot);
            }
        }
        return List.copyOf(roots);
    }

    @Override
    public List<Plot> ownedBy(UUID owner) {
        return plots.ownedBy(owner);
    }

    @Override
    public int countEverywhere(UUID owner) {
        return plots.countEverywhere(owner);
    }

    @Override
    public int countIn(UUID owner, String world) {
        return plots.countIn(owner, world);
    }

    @Override
    public void save(Plot plot) {
        Objects.requireNonNull(plot, "plot");
        plots.save(plot);
    }

    @Override
    public <T> T locked(PlotId id, java.util.function.Supplier<T> work) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(work, "work");
        return plots.locked(rootOf(id), work);
    }

    @Override
    public void delete(PlotId id) {
        Objects.requireNonNull(id, "id");
        plots.delete(id);
    }
}
