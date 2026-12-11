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

/**
 * The one place a merged plot becomes the plot it belongs to.
 *
 * <p>Everything in this plugin asks the plot store: the protection layer on every block event, the flags,
 * the trust list, the gallery, the sign, the personality. If each of them had to remember that a plot might
 * be part of a merge, one of them would forget, and the one that forgot would be a visitor who can break
 * blocks in one half of a merged plot and not the other. Every competitor in this market has shipped that.
 *
 * <p>So it is settled here, once, in front of the store. A merged member answers with its root's plot, and
 * nothing above this layer knows merges exist.
 *
 * <p>Two calls are deliberately not the same:
 *
 * <p>{@link #all} hands back the roots only. A merged area is one build, and a gallery listing it four
 * times would be four rows for one place.
 *
 * <p>{@link #ownedBy} hands back every plot, members included. A limit counts land, and somebody holding a
 * four plot merge is holding four plots' worth of the world: a merge that cost one slot would be the way to
 * hold the whole map.
 */
@NullMarked
public final class MergedPlots implements PlotRepository {

    private final PlotRepository plots;
    private final MergeRepository merges;

    public MergedPlots(PlotRepository plots, MergeRepository merges) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.merges = Objects.requireNonNull(merges, "merges");
    }

    /** What a position's plot really is: itself, or the root of the merge holding it. */
    public PlotId rootOf(PlotId id) {
        Objects.requireNonNull(id, "id");
        return merges.groupHolding(id).map(Merged::root).orElse(id);
    }

    @Override
    public Optional<Plot> find(PlotId id) {
        Objects.requireNonNull(id, "id");
        return plots.find(rootOf(id));
    }

    /**
     * Every plot carrying this name, answered through the merge the way everything else here is.
     *
     * <p>A member of a group is named by its root, because a name belongs to the build and a merged
     * build is one build. Without this a player who named a merged plot could reach half of it.
     */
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

    /** Locked by the root, which is the plot every member of a group reads and writes. */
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
