package com.uxplima.plots.adapter.inbound;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.adapter.outbound.work.PlotWorkQueue;
import com.uxplima.plots.application.WhatTheyOwn;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.FloorPattern;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * Laying one of the world's floors on a plot.
 *
 * <p><b>No picture is taken first, and that is deliberate.</b> The four verbs that photograph a plot are
 * the four that write over what somebody built. This writes one layer of ground and leaves everything
 * standing on it exactly where it is, so a floor laid by mistake is undone by laying the old one again,
 * and a snapshot per repaint would fill an operator's disk with pictures of the same build.
 *
 * <p><b>The gate is asked before the work and never during it.</b> Whether somebody may lay a floor is a
 * question for the unlock store, which is a database, so it is asked on the async lane rather than on the
 * thread the command arrived on.
 *
 * <p>A floor is granted by a permission node or by a purchase, and both are the same question here:
 * {@link WhatTheyOwn} answers it, and it answers it the same way for a floor as for a disc, under the
 * namespace {@link FloorPattern#KIND}. There is no price in the world's catalogue, because what something
 * costs belongs where things are sold and not where they are described.
 */
@NullMarked
public final class PlotFloors {

    private final PlotOperations operations;
    private final WhatTheyOwn owning;
    private final Messages messages;
    private final Scheduler scheduler;

    public PlotFloors(PlotOperations operations, WhatTheyOwn owning, Messages messages, Scheduler scheduler) {
        this.operations = Objects.requireNonNull(operations, "operations");
        this.owning = Objects.requireNonNull(owning, "owning");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    /**
     * Repaint the ground of a plot with the floor they named.
     *
     * <p>A name this world does not offer is answered by name rather than by a list. An owner who typed
     * one letter wrong wants to see what they typed, and the list is a verb of its own.
     */
    public void lay(Player owner, PlotId plot, PlotWorldSpec world, String named) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(named, "named");

        Optional<FloorPattern> wanted = world.floor(named);
        if (wanted.isEmpty()) {
            messages.send(owner, Keys.PLOT_FLOOR_UNKNOWN, Text.placeholder("floor", named));
            return;
        }
        FloorPattern pattern = wanted.get();
        scheduler.async(() -> {
            if (!mayLay(owner, pattern)) {
                messages.send(owner, Keys.PLOT_FLOOR_LOCKED, Text.placeholder("floor", pattern.id()));
                return;
            }
            messages.send(owner, Keys.PLOT_FLOOR_LAYING, Text.placeholder("floor", pattern.id()));
            operations.setFloor(plot, world, pattern.sequence(), pattern.tile(), done -> told(owner, done));
        });
    }

    /** What this world offers, and which of them this player may lay. */
    public void list(Player owner, PlotWorldSpec world) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(world, "world");

        if (world.floors().isEmpty()) {
            messages.send(owner, Keys.PLOT_FLOOR_NONE);
            return;
        }
        scheduler.async(() -> {
            for (FloorPattern pattern : world.floors()) {
                messages.send(
                        owner,
                        mayLay(owner, pattern) ? Keys.PLOT_FLOOR_ROW : Keys.PLOT_FLOOR_ROW_LOCKED,
                        Text.placeholder("floor", pattern.id()),
                        Text.placeholder(
                                "blocks", String.valueOf(pattern.sequence().size())));
            }
        });
    }

    /** Every floor a world offers, by name, which is what a suggestion draws. */
    public static List<String> namesIn(PlotWorldSpec world) {
        Objects.requireNonNull(world, "world");
        List<String> names = new ArrayList<>();
        for (FloorPattern pattern : world.floors()) {
            names.add(pattern.id());
        }
        return List.copyOf(names);
    }

    /**
     * Whether this player may lay this floor.
     *
     * <p>Reads the unlock store, so it is only ever called from the async lane.
     */
    private boolean mayLay(Player owner, FloorPattern pattern) {
        return owning.mayUse(
                owner.getUniqueId(),
                new WhatTheyOwn.OnOffer(FloorPattern.KIND, pattern.id(), pattern.permission(), null));
    }

    /** Say it is done, with the number, because a floor that changed nothing looks the same as a refusal. */
    private void told(Player owner, PlotWorkQueue.Outcome done) {
        messages.send(owner, Keys.PLOT_FLOOR_DONE, Text.placeholder("changed", String.valueOf(done.blocksChanged())));
    }
}
