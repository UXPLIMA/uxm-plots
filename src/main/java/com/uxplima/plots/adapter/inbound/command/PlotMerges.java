package com.uxplima.plots.adapter.inbound.command;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.application.MergePlots;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotGrid;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.merge.Merged;
import com.uxplima.plots.domain.merge.Side;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * Joining two plots and letting them go again, blocks and all.
 *
 * <p>The rows are written first and the blocks follow. That order matters both ways round: a merge whose
 * road came out before the rows were written would leave an open seam between two plots the plugin still
 * thinks are separate, which is a hole in the protection; and a merge whose rows were written and whose
 * road stayed is one wall in the middle of somebody's plot, which is ugly and harmless.
 *
 * <p>Between the two, harmless wins.
 */
@NullMarked
public final class PlotMerges {

    private final MergePlots merging;
    private final PlotOperations operations;
    private final PlotWorlds worlds;
    private final Messages messages;
    private final java.util.function.ToIntFunction<java.util.UUID> most;

    /**
     * Whether a plot is an entry being judged.
     *
     * <p>A merge opens the seam between two plots and an unmerge writes it back, and both are blocks at the
     * edge of the build. Requirement fifty three freezes an entry against every edit, and every other verb
     * that changes a plot asked; this one did not, so an entrant could join the plot next door to their
     * entry while people voted on it.
     */
    private final java.util.function.Predicate<PlotId> judged;

    public PlotMerges(
            MergePlots merging,
            PlotOperations operations,
            PlotWorlds worlds,
            Messages messages,
            java.util.function.ToIntFunction<java.util.UUID> most,
            java.util.function.Predicate<PlotId> judged) {
        this.judged = Objects.requireNonNull(judged, "judged");
        this.merging = Objects.requireNonNull(merging, "merging");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.most = Objects.requireNonNull(most, "most");
    }

    /** Join the plot next door. */
    public void merge(Player owner, PlotId here, String written) {
        Optional<Side> side = Side.parse(written);
        if (side.isEmpty()) {
            messages.send(owner, Keys.PLOT_MERGE_UNKNOWN_SIDE);
            return;
        }
        // Both sides of the seam, before any row is written: joining a plot onto an entry is an edit to the
        // entry, and so is joining an entry onto a plot.
        if (judged.test(here) || judged.test(new PlotId(here.world(), side.get().from(here.coordinates())))) {
            messages.send(owner, Keys.REFUSED_BEING_JUDGED);
            return;
        }
        // How many this owner may hold as one: the world's floor and whatever their best build has
        // earned. Requirement seventy five says a level unlocks more merges, and the table that
        // works that out was read by nothing at all until this line.
        MergePlots.Outcome outcome =
                merging.merge(owner.getUniqueId(), here, side.get(), most.applyAsInt(owner.getUniqueId()));
        said(owner, outcome);
        if (outcome instanceof MergePlots.Outcome.Joined joined) {
            messages.send(owner, Keys.PLOT_MERGE_WORKING);
            worlds.find(here.world()).ifPresent(world -> {
                openTheSeamsItCloses(joined, world);
                openTheCrossingsItCloses(joined, world);
            });
        }
    }

    /** Break the group up and put the roads back. */
    public void unmerge(Player owner, PlotId here) {
        // Every plot in the group, because every seam in it is written back.
        if (merging.groupOf(here).map(Merged::members).orElse(Set.of(here)).stream()
                .anyMatch(judged)) {
            messages.send(owner, Keys.REFUSED_BEING_JUDGED);
            return;
        }
        MergePlots.Outcome outcome = merging.unmerge(owner.getUniqueId(), here);
        said(owner, outcome);
        if (outcome instanceof MergePlots.Outcome.Parted parted) {
            // Parted by their owner, so every plot is still theirs and every wall is painted as held.
            worlds.find(here.world())
                    .ifPresent(world -> putTheRoadsBack(operations, parted.were(), world, plot -> true));
        }
    }

    /**
     * Open the road between every plot that came in and every plot of the group it joined that is next door.
     *
     * <p>Not only the one between the plot they stood on and the one they named. Closing a square of four
     * from its last corner puts that corner next to two plots of the group, and opening one road left the
     * other standing with a wall on each side of it, inside what is now one plot. Roads between two plots that
     * were already one build are left alone: they are open, and opening one writes air over it.
     */
    private void openTheSeamsItCloses(MergePlots.Outcome.Joined joined, PlotWorldSpec world) {
        Set<PlotId> all = joined.merged().members();
        for (PlotId one : joined.brought()) {
            for (Side side : Side.values()) {
                PlotId next = new PlotId(one.world(), side.from(one.coordinates()));
                if (all.contains(next) && !joined.brought().contains(next)) {
                    operations.openTheSeam(joined.merged().root(), one, next, all, world, done -> {});
                }
            }
        }
    }

    /**
     * Open every crossing this merge closes in, and no other.
     *
     * <p>Only those, which are the ones with a plot that came in and a plot that was already there round them:
     * opening a crossing writes air over it, and one opened by an earlier merge may have been built on since.
     */
    private void openTheCrossingsItCloses(MergePlots.Outcome.Joined joined, PlotWorldSpec world) {
        Set<PlotId> all = joined.merged().members();
        List<PlotCoordinates> squares = all.stream().map(PlotId::coordinates).toList();
        Set<PlotCoordinates> brought =
                joined.brought().stream().map(PlotId::coordinates).collect(java.util.stream.Collectors.toSet());
        for (PlotCoordinates corner : PlotGrid.crossingsAmong(squares)) {
            List<PlotCoordinates> round = PlotGrid.cornersRound(corner);
            boolean newcomer = round.stream().anyMatch(brought::contains);
            boolean settled = round.stream().anyMatch(square -> !brought.contains(square));
            if (newcomer && settled) {
                operations.openTheCrossing(
                        joined.merged().root(), new PlotId(joined.taken().world(), corner), all, world, done -> {});
            }
        }
    }

    /**
     * Put a road back between every pair of plots that were next door to each other.
     *
     * <p>Every pair rather than every plot, because the roads are between them. A group of four in a square
     * has four seams, and walking the pairs finds all of them without anybody writing down which.
     *
     * <p>Public and on its own because a group is broken up in two ways, and both have to leave the ground
     * the same: by its owner, here, and by the plot changing hands, where the rows went and the open roads
     * stayed between plots that now belong to different people, or to nobody.
     */
    public static void putTheRoadsBack(
            PlotOperations operations,
            Set<PlotId> were,
            PlotWorldSpec world,
            java.util.function.Predicate<PlotId> stillHeld) {
        for (PlotId one : were) {
            // East and south only, so each pair is met once from its west or north end. Walking all four sides
            // met every pair from both ends and wrote every seam twice.
            for (Side side : List.of(Side.EAST, Side.SOUTH)) {
                PlotId next = new PlotId(one.world(), side.from(one.coordinates()));
                if (were.contains(next)) {
                    operations.closeTheSeam(one, next, world, stillHeld, done -> {});
                }
            }
        }
        for (PlotCoordinates corner :
                PlotGrid.crossingsAmong(were.stream().map(PlotId::coordinates).toList())) {
            PlotId named = were.iterator().next();
            operations.closeTheCrossing(new PlotId(named.world(), corner), world, true, done -> {});
        }
    }

    private void said(Player owner, MergePlots.Outcome outcome) {
        switch (outcome) {
            case MergePlots.Outcome.Joined joined ->
                messages.send(
                        owner,
                        Keys.PLOT_MERGE_JOINED,
                        Text.placeholder("size", String.valueOf(joined.merged().size())));
            case MergePlots.Outcome.Parted parted -> messages.send(owner, Keys.PLOT_MERGE_PARTED);
            case MergePlots.Outcome.AlreadyOne one -> messages.send(owner, Keys.PLOT_MERGE_ALREADY_ONE);
            case MergePlots.Outcome.NotMerged none -> messages.send(owner, Keys.PLOT_MERGE_NOT_MERGED);
            case MergePlots.Outcome.NotClaimed none -> messages.send(owner, Keys.PLOT_NOT_CLAIMED);
            case MergePlots.Outcome.NotTheirs theirs -> messages.send(owner, Keys.PLOT_MERGE_NOT_THEIRS);
            case MergePlots.Outcome.TooMany many ->
                messages.send(owner, Keys.PLOT_MERGE_TOO_MANY, Text.placeholder("most", String.valueOf(many.most())));
        }
    }
}
