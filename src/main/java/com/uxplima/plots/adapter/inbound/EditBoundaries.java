package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.hook.edit.EditBoundary;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class EditBoundaries implements EditBoundary {

    private final PlotWorlds worlds;
    private final PlotRepository plots;
    private final Consumer<Edit> refusal;

    private final java.util.function.Predicate<PlotId> judged;

    private final java.util.function.Supplier<java.util.List<String>> forbidden;

    private final PlotLocations where;

    public EditBoundaries(
            PlotWorlds worlds,
            PlotRepository plots,
            Consumer<Edit> refusal,
            java.util.function.Predicate<PlotId> judged,
            java.util.function.Supplier<java.util.List<String>> forbidden) {
        this(new PlotLocations(worlds), worlds, plots, refusal, judged, forbidden);
    }

    public EditBoundaries(
            PlotLocations where,
            PlotWorlds worlds,
            PlotRepository plots,
            Consumer<Edit> refusal,
            java.util.function.Predicate<PlotId> judged,
            java.util.function.Supplier<java.util.List<String>> forbidden) {
        this.where = Objects.requireNonNull(where, "where");
        this.forbidden = Objects.requireNonNull(forbidden, "forbidden");
        this.judged = Objects.requireNonNull(judged, "judged");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.refusal = Objects.requireNonNull(refusal, "refusal");
    }

    @Override
    public boolean mayChange(Edit edit, int x, int y, int z) {
        Objects.requireNonNull(edit, "edit");
        PlotWorldSpec world = worlds.find(edit.world()).orElse(null);
        if (world == null || !world.guardEdits()) {
            return true;
        }
        if (edit.holds(PlotAccess.BYPASS)) {
            return true;
        }
        Optional<PlotId> at = where.plotAt(edit.world(), x, z);
        if (at.isEmpty()) {
            return false;
        }
        PlotId id = at.get();
        if (where.onALockedWall(edit.world(), x, z)) {
            return false;
        }
        if (judged.test(id)) {
            return false;
        }
        Plot plot = plots.find(id).orElse(null);
        if (plot == null) {
            return false;
        }
        return plot.may(edit.player(), TrustGrade.BUILD);
    }

    @Override
    public boolean mayWrite(Edit edit, int x, int y, int z, String block) {
        return mayChange(edit, x, y, z) && !forbiddenIn(edit, block);
    }

    @Override
    public boolean mayCreate(Edit edit, int x, int y, int z, String entity) {
        return mayChange(edit, x, y, z) && !forbiddenIn(edit, entity);
    }

    private boolean forbiddenIn(Edit edit, String id) {
        PlotWorldSpec world = worlds.find(edit.world()).orElse(null);
        if (world == null || !world.guardEdits() || edit.holds(PlotAccess.BYPASS)) {
            return false;
        }
        String bare = id.substring(id.indexOf(':') + 1).trim().toUpperCase(java.util.Locale.ROOT);
        for (String written : forbidden.get()) {
            if (written.trim().toUpperCase(java.util.Locale.ROOT).equals(bare)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void refused(Edit edit) {
        refusal.accept(edit);
    }
}
