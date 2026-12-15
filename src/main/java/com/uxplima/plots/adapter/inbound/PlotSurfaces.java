package com.uxplima.plots.adapter.inbound;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.adapter.outbound.work.PlotWorkQueue;
import com.uxplima.plots.application.WhatTheyOwn;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.BlockPattern;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.Surface;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotSurfaces {

    private record Words(Keys unknown, Keys locked, Keys laying, Keys done, Keys none, Keys row, Keys rowLocked) {}

    private static final Map<Surface, Words> WORDS = Map.of(
            Surface.FLOOR,
            new Words(
                    Keys.PLOT_FLOOR_UNKNOWN,
                    Keys.PLOT_FLOOR_LOCKED,
                    Keys.PLOT_FLOOR_LAYING,
                    Keys.PLOT_FLOOR_DONE,
                    Keys.PLOT_FLOOR_NONE,
                    Keys.PLOT_FLOOR_ROW,
                    Keys.PLOT_FLOOR_ROW_LOCKED),
            Surface.WALL,
            new Words(
                    Keys.PLOT_WALL_UNKNOWN,
                    Keys.PLOT_WALL_LOCKED,
                    Keys.PLOT_WALL_LAYING,
                    Keys.PLOT_WALL_DONE,
                    Keys.PLOT_WALL_NONE,
                    Keys.PLOT_WALL_ROW,
                    Keys.PLOT_WALL_ROW_LOCKED),
            Surface.GROUND,
            new Words(
                    Keys.PLOT_GROUND_UNKNOWN,
                    Keys.PLOT_GROUND_LOCKED,
                    Keys.PLOT_GROUND_LAYING,
                    Keys.PLOT_GROUND_DONE,
                    Keys.PLOT_GROUND_NONE,
                    Keys.PLOT_GROUND_ROW,
                    Keys.PLOT_GROUND_ROW_LOCKED),
            Surface.BORDER,
            new Words(
                    Keys.PLOT_BORDER_UNKNOWN,
                    Keys.PLOT_BORDER_LOCKED,
                    Keys.PLOT_BORDER_LAYING,
                    Keys.PLOT_BORDER_DONE,
                    Keys.PLOT_BORDER_NONE,
                    Keys.PLOT_BORDER_ROW,
                    Keys.PLOT_BORDER_ROW_LOCKED));

    @FunctionalInterface
    public interface Photograph {
        void thenRun(PlotId plot, PlotWorldSpec world, Runnable then, Runnable failed);
    }

    private final PlotOperations operations;
    private final Photograph photograph;
    private final WhatTheyOwn owning;
    private final Messages messages;
    private final Scheduler scheduler;

    private final java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf;

    public PlotSurfaces(
            PlotOperations operations,
            Photograph photograph,
            WhatTheyOwn owning,
            Messages messages,
            Scheduler scheduler,
            java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf) {
        this.squaresOf = Objects.requireNonNull(squaresOf, "squaresOf");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.photograph = Objects.requireNonNull(photograph, "photograph");
        this.owning = Objects.requireNonNull(owning, "owning");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    public void lay(Player owner, PlotId plot, PlotWorldSpec world, Surface surface, String named) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(surface, "surface");
        Objects.requireNonNull(named, "named");

        Words words = wordsFor(surface);
        Optional<BlockPattern> wanted = world.pattern(surface, named);
        if (wanted.isEmpty()) {
            messages.send(owner, words.unknown(), Text.placeholder("pattern", named));
            return;
        }
        BlockPattern pattern = wanted.get();
        scheduler.async(() -> {
            if (!mayLay(owner, surface, pattern)) {
                messages.send(owner, words.locked(), Text.placeholder("pattern", pattern.id()));
                return;
            }
            messages.send(owner, words.laying(), Text.placeholder("pattern", pattern.id()));
            if (surface.canBuryABuild()) {
                photograph.thenRun(
                        plot,
                        world,
                        () -> write(owner, plot, world, surface, pattern, words),
                        () -> messages.send(owner, Keys.PLOT_SNAPSHOT_FAILED));
                return;
            }
            write(owner, plot, world, surface, pattern, words);
        });
    }

    public void list(Player owner, PlotWorldSpec world, Surface surface) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(surface, "surface");

        Words words = wordsFor(surface);
        if (world.patternsFor(surface).isEmpty()) {
            messages.send(owner, words.none());
            return;
        }
        scheduler.async(() -> {
            for (BlockPattern pattern : world.patternsFor(surface)) {
                messages.send(
                        owner,
                        mayLay(owner, surface, pattern) ? words.row() : words.rowLocked(),
                        Text.placeholder("pattern", pattern.id()),
                        Text.placeholder(
                                "blocks", String.valueOf(pattern.sequence().size())));
            }
        });
    }

    private void write(
            Player owner, PlotId plot, PlotWorldSpec world, Surface surface, BlockPattern pattern, Words words) {
        operations.setSurface(
                plot,
                world,
                surface,
                pattern.sequence(),
                pattern.tile(),
                squaresOf.apply(plot).stream().map(PlotId::coordinates).toList(),
                done -> told(owner, words, done));
    }

    public static List<String> namesIn(PlotWorldSpec world, Surface surface) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(surface, "surface");
        List<String> names = new ArrayList<>();
        for (BlockPattern pattern : world.patternsFor(surface)) {
            names.add(pattern.id());
        }
        return List.copyOf(names);
    }

    private boolean mayLay(Player owner, Surface surface, BlockPattern pattern) {
        return owning.mayUse(
                owner.getUniqueId(), new WhatTheyOwn.OnOffer(surface.kind(), pattern.id(), pattern.permission(), null));
    }

    private static Words wordsFor(Surface surface) {
        return Objects.requireNonNull(WORDS.get(surface), "no words for " + surface);
    }

    private void told(Player owner, Words words, PlotWorkQueue.Outcome done) {
        messages.send(owner, words.done(), Text.placeholder("changed", String.valueOf(done.blocksChanged())));
    }
}
