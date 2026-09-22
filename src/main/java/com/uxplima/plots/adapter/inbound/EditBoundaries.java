package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.hook.edit.EditBoundary;
import org.jspecify.annotations.NullMarked;

/**
 * Holding a world editor's edit inside the plot the player may build on.
 *
 * <p><b>An edit goes through no event a server plugin can listen for.</b> Every protection this plugin has
 * is a Bukkit listener, and not one of them sees a {@code //set}: a plugin that guards its plots with block
 * listeners alone is a plugin one command walks straight through, and the first player to notice owns every
 * build on the server. That is the hole this closes, and it is the reason the brief asks for it.
 *
 * <p><b>A block outside the boundary is not written; the rest of the edit still is.</b> Aborting the whole
 * edit would leave half of it applied with nothing saying which half. Refusing block by block leaves
 * everything inside the plot written and everything outside it untouched, which is what the player asked
 * for and the only outcome they can reason about.
 *
 * <p><b>Asked once per block, on the editor's own thread.</b> So it reads nothing but memory: the grid is
 * arithmetic and the plots are already held. Which plot a block is in is worked out and then remembered for
 * the run of one edit, because a fill over one plot asks the same question a hundred thousand times.
 *
 * <p>A world this plugin does not run, and a world whose operator turned the guard off, are left entirely
 * alone. So is anybody holding {@link PlotAccess#BYPASS}, which is how staff fix a world.
 */
@NullMarked
public final class EditBoundaries implements EditBoundary {

    private final PlotWorlds worlds;
    private final PlotRepository plots;
    private final Consumer<Edit> refusal;

    /**
     * Whether a plot is an entry being judged.
     *
     * <p>Requirement fifty three freezes an entry against every edit until judging closes, and a world
     * editor's edit is the one no listener sees: the owner, who may build on their own plot, could fill or
     * paste over their entry while people voted on it. Asked here like every other way onto the blocks.
     */
    private final java.util.function.Predicate<PlotId> judged;

    public EditBoundaries(
            PlotWorlds worlds,
            PlotRepository plots,
            Consumer<Edit> refusal,
            java.util.function.Predicate<PlotId> judged) {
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
            // Not a plot world of ours, or a world whose operator runs their own arrangement. Neither is
            // ours to hold anybody inside.
            return true;
        }
        if (edit.holds(PlotAccess.BYPASS)) {
            return true;
        }
        Optional<PlotCoordinates> at = world.grid().plotAt(x, z);
        if (at.isEmpty()) {
            // A road. Nobody builds there by hand and nobody edits there either.
            return false;
        }
        PlotId id = new PlotId(edit.world(), at.get());
        if (judged.test(id)) {
            // Before the plot's own rights, because this refuses the owner too, and the owner is the one
            // the freeze exists to stop.
            return false;
        }
        Plot plot = plots.find(id).orElse(null);
        if (plot == null) {
            // Unclaimed. A player with no plot rights has no edit, and an edit over empty ground is the
            // cheapest way there is to take a hundred plots nobody has claimed yet.
            return false;
        }
        return plot.may(edit.player(), TrustGrade.BUILD);
    }

    @Override
    public void refused(Edit edit) {
        refusal.accept(edit);
    }
}
