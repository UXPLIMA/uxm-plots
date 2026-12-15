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

@NullMarked
public final class PlotMerges {

    private final MergePlots merging;
    private final PlotOperations operations;
    private final PlotWorlds worlds;
    private final Messages messages;
    private final java.util.function.ToIntFunction<java.util.UUID> most;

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

    public void merge(Player owner, PlotId here, String written) {
        Optional<Side> side = Side.parse(written);
        if (side.isEmpty()) {
            messages.send(owner, Keys.PLOT_MERGE_UNKNOWN_SIDE);
            return;
        }
        if (judged.test(here) || judged.test(new PlotId(here.world(), side.get().from(here.coordinates())))) {
            messages.send(owner, Keys.REFUSED_BEING_JUDGED);
            return;
        }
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

    public void unmerge(Player owner, PlotId here) {
        if (merging.groupOf(here).map(Merged::members).orElse(Set.of(here)).stream()
                .anyMatch(judged)) {
            messages.send(owner, Keys.REFUSED_BEING_JUDGED);
            return;
        }
        MergePlots.Outcome outcome = merging.unmerge(owner.getUniqueId(), here);
        said(owner, outcome);
        if (outcome instanceof MergePlots.Outcome.Parted parted) {
            worlds.find(here.world())
                    .ifPresent(world -> putTheRoadsBack(operations, parted.were(), world, plot -> true));
        }
    }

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

    public static void putTheRoadsBack(
            PlotOperations operations,
            Set<PlotId> were,
            PlotWorldSpec world,
            java.util.function.Predicate<PlotId> stillHeld) {
        for (PlotId one : were) {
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
