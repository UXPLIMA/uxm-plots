package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;

/**
 * The ground a player may edit from where they stand, in the shape FastAsyncWorldEdit asks for it.
 *
 * <p>FastAsyncWorldEdit ships with {@code region-restrictions} on. It then lets a player edit only inside a region a
 * protection plugin has named for them, and refuses the rest before any boundary of ours is asked. A plot world with
 * nobody naming a region was a world where no player could edit at all. This names one: the build the player is
 * standing in, every piece of it, when they may build there.
 *
 * <p>It is the coarse answer and {@link EditBoundaries} is still the exact one. A merged build's pieces include the
 * roads its merge opened, and the boundary still asks every block about the freeze and the forbidden list. So the two
 * never disagree about where an edit may land: this only stops FastAsyncWorldEdit refusing the whole of it.
 *
 * <p>Asked on the editor's own thread, like the boundary, so it reads nothing but memory.
 */
@NullMarked
public final class EditRegions {

    /** Everything a world can hold, for a player who holds {@link PlotAccess#BYPASS}. */
    static final PlotBounds EVERYWHERE = new PlotBounds(-30_000_000, -30_000_000, 30_000_000, 30_000_000);

    private final PlotLocations where;
    private final PlotWorlds worlds;
    private final PlotRepository plots;
    private final Predicate<PlotId> judged;
    private final Function<PlotId, Set<PlotId>> squaresOf;

    /**
     * @param where the lookup every listener reads places through, the ground a merge opened included
     * @param judged whether a plot is an entry being judged, which nobody edits
     * @param squaresOf every square of the build a square belongs to
     */
    public EditRegions(
            PlotLocations where,
            PlotWorlds worlds,
            PlotRepository plots,
            Predicate<PlotId> judged,
            Function<PlotId, Set<PlotId>> squaresOf) {
        this.where = Objects.requireNonNull(where, "where");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.judged = Objects.requireNonNull(judged, "judged");
        this.squaresOf = Objects.requireNonNull(squaresOf, "squaresOf");
    }

    /**
     * The pieces of ground this player may edit, standing at this column.
     *
     * <p>Empty when there is none, which is also the answer in a world this plugin does not run or does not guard: a
     * region named there would be a claim over ground somebody else's rule decides.
     *
     * @param ownerOnly FastAsyncWorldEdit's owner mode, where being trusted to build is not enough
     * @param holds whether the player holds a permission node, answered by the editor
     */
    public List<PlotBounds> editable(
            UUID player, String world, int blockX, int blockZ, boolean ownerOnly, Predicate<String> holds) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(holds, "holds");
        PlotWorldSpec spec = worlds.find(world).orElse(null);
        if (spec == null || !spec.guardEdits()) {
            return List.of();
        }
        if (holds.test(PlotAccess.BYPASS)) {
            return List.of(EVERYWHERE);
        }
        Optional<PlotId> at = where.plotAt(world, blockX, blockZ);
        if (at.isEmpty() || judged.test(at.get())) {
            return List.of();
        }
        Plot plot = plots.find(at.get()).orElse(null);
        if (plot == null) {
            return List.of();
        }
        boolean may = ownerOnly ? plot.isOwner(player) : plot.may(player, TrustGrade.BUILD);
        if (!may) {
            return List.of();
        }
        List<com.uxplima.plots.domain.PlotCoordinates> squares =
                squaresOf.apply(at.get()).stream().map(PlotId::coordinates).toList();
        // A world that keeps its walls keeps them out of the region too, or the editor writes over them.
        return spec.wallsEditable()
                ? spec.grid().piecesOf(squares)
                : spec.grid().piecesInsideTheWalls(squares);
    }
}
