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

@NullMarked
public final class EditRegions {

    static final PlotBounds EVERYWHERE = new PlotBounds(-30_000_000, -30_000_000, 30_000_000, 30_000_000);

    private final PlotLocations where;
    private final PlotWorlds worlds;
    private final PlotRepository plots;
    private final Predicate<PlotId> judged;
    private final Function<PlotId, Set<PlotId>> squaresOf;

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
        return spec.wallsEditable()
                ? spec.grid().piecesOf(squares)
                : spec.grid().piecesInsideTheWalls(squares);
    }
}
