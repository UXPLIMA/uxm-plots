package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.adapter.outbound.work.PlotWorkQueue;
import com.uxplima.plots.application.WhatTheyOwn;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.BiomeChoice;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * Putting one of the world's biomes on a plot.
 *
 * <p>Its own verb rather than a fifth face, because a biome is not a pattern. A floor is a list of
 * materials since a chequerboard is a thing people want; a plot has exactly one biome, and a list would be
 * grass that changed colour every four blocks for no reason anybody asked for.
 *
 * <p>Everything else is the same shape as the faces, deliberately: the catalogue is the world's, the gate
 * is {@link WhatTheyOwn} under {@link BiomeChoice#KIND}, the gate is asked on the async lane because it
 * reads the unlock store, and the work goes through the same queue so it cannot run across a reset.
 *
 * <p><b>No picture is taken.</b> A biome writes no block. There is nothing to lose and nothing to put back.
 */
@NullMarked
public final class PlotBiomes {

    private final PlotOperations operations;
    private final WhatTheyOwn owning;
    private final Messages messages;
    private final Scheduler scheduler;

    /** Every plot of the build a plot belongs to, so a biome goes over the whole of it. */
    private final java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf;

    public PlotBiomes(
            PlotOperations operations,
            WhatTheyOwn owning,
            Messages messages,
            Scheduler scheduler,
            java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf) {
        this.squaresOf = Objects.requireNonNull(squaresOf, "squaresOf");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.owning = Objects.requireNonNull(owning, "owning");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    /** Put the biome they named on the plot they are standing on. */
    public void set(Player owner, PlotId plot, PlotWorldSpec world, String named) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(named, "named");

        Optional<BiomeChoice> wanted = world.biomeChoice(named);
        if (wanted.isEmpty()) {
            messages.send(owner, Keys.PLOT_BIOME_UNKNOWN, Text.placeholder("biome", named));
            return;
        }
        BiomeChoice choice = wanted.get();
        scheduler.async(() -> {
            if (!maySet(owner, choice)) {
                messages.send(owner, Keys.PLOT_BIOME_LOCKED, Text.placeholder("biome", choice.id()));
                return;
            }
            messages.send(owner, Keys.PLOT_BIOME_SETTING, Text.placeholder("biome", choice.id()));
            // An operator can write a biome this server has never heard of, and a data pack can be
            // removed after they wrote it. Saying so by name beats a job that changes nothing.
            if (operations
                    .setBiome(
                            plot,
                            world,
                            choice.biome(),
                            squaresOf.apply(plot).stream()
                                    .map(PlotId::coordinates)
                                    .toList(),
                            done -> told(owner, done))
                    .isEmpty()) {
                messages.send(owner, Keys.PLOT_BIOME_NOT_ON_THIS_SERVER, Text.placeholder("biome", choice.id()));
            }
        });
    }

    /** What this world offers, and which of them this player may set. */
    public void list(Player owner, PlotWorldSpec world) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(world, "world");

        if (world.biomes().isEmpty()) {
            messages.send(owner, Keys.PLOT_BIOME_NONE);
            return;
        }
        scheduler.async(() -> {
            for (BiomeChoice choice : world.biomes()) {
                messages.send(
                        owner,
                        maySet(owner, choice) ? Keys.PLOT_BIOME_ROW : Keys.PLOT_BIOME_ROW_LOCKED,
                        Text.placeholder("biome", choice.id()));
            }
        });
    }

    /**
     * Whether this player may set this biome.
     *
     * <p>Reads the unlock store, so it is only ever called from the async lane.
     */
    private boolean maySet(Player owner, BiomeChoice choice) {
        return owning.mayUse(
                owner.getUniqueId(), new WhatTheyOwn.OnOffer(BiomeChoice.KIND, choice.id(), choice.permission(), null));
    }

    private void told(Player owner, PlotWorkQueue.Outcome done) {
        messages.send(owner, Keys.PLOT_BIOME_DONE, Text.placeholder("changed", String.valueOf(done.blocksChanged())));
    }
}
