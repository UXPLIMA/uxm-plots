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

    /**
     * The forbidden list, the same one a block put down by hand is read against.
     *
     * <p>An edit was told where and by whom and never what, so a player allowed to edit their own plot could
     * fill it with command blocks or paste a schematic full of spawners. The library says what an edit writes
     * now, and the list is asked of it.
     */
    private final java.util.function.Supplier<java.util.List<String>> forbidden;

    /** Where a column is, the ground a merge opened included. */
    private final PlotLocations where;

    public EditBoundaries(
            PlotWorlds worlds,
            PlotRepository plots,
            Consumer<Edit> refusal,
            java.util.function.Predicate<PlotId> judged,
            java.util.function.Supplier<java.util.List<String>> forbidden) {
        this(new PlotLocations(worlds), worlds, plots, refusal, judged, forbidden);
    }

    /** The same, reading places through the lookup every listener reads them through. */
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
            // Not a plot world of ours, or a world whose operator runs their own arrangement. Neither is
            // ours to hold anybody inside.
            return true;
        }
        if (edit.holds(PlotAccess.BYPASS)) {
            return true;
        }
        // Through the lookup rather than the grid, so the road a merge opened is the build's here too. Read
        // from the grid it refused the owner's own edit across the middle of their merged plot.
        Optional<PlotId> at = where.plotAt(edit.world(), x, z);
        if (at.isEmpty()) {
            // A road. Nobody builds there by hand and nobody edits there either.
            return false;
        }
        PlotId id = at.get();
        if (where.onALockedWall(edit.world(), x, z)) {
            // The world keeps its walls, so an edit across the whole plot stops one block short of them.
            return false;
        }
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

    /** A block written by an edit: where it may go, and whether it is on the forbidden list. */
    @Override
    public boolean mayWrite(Edit edit, int x, int y, int z, String block) {
        return mayChange(edit, x, y, z) && !forbiddenIn(edit, block);
    }

    /** An entity an edit makes, which is how a command block minecart arrives in a paste. */
    @Override
    public boolean mayCreate(Edit edit, int x, int y, int z, String entity) {
        return mayChange(edit, x, y, z) && !forbiddenIn(edit, entity);
    }

    /**
     * Whether what an edit writes is on the list, in a world this plugin holds edits in.
     *
     * <p>The id comes namespaced, {@code minecraft:command_block}, and the list is written the way a block or an
     * entity is named, {@code COMMAND_BLOCK}: the part after the colon, in capitals, is the same word. Staff and
     * a world that runs its own arrangement are let past, as they are for the boundary itself.
     */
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
