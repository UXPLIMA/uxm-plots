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

/**
 * Laying one of the world's patterns on a face of a plot.
 *
 * <p><b>One verb for three faces.</b> A floor, a wall and a border are the same thing over different
 * shapes: the same catalogue, the same gate, the same plan. Three of these written separately would be
 * three chances to get the gate wrong, and the one that was wrong would be whichever face an operator
 * happened not to sell.
 *
 * <p><b>Three of the four take no picture first, and one of them does.</b> A floor, a wall and a border
 * write one course each, and each of those courses is part of the shell the generator laid: nothing is
 * standing in them, so a pattern laid by mistake is undone by laying the old one again and a snapshot per
 * repaint would fill an operator's disk with pictures of the same build. The ground is the body a plot has
 * been hollowed out of, so a basement or a mine is inside it, and that is a build like any other. The face
 * says which it is; this does not decide.
 *
 * <p><b>The gate is asked before the work and never during it.</b> Whether somebody may lay a pattern is a
 * question for the unlock store, which is a database, so it is asked on the async lane rather than on the
 * thread the command arrived on.
 *
 * <p>A pattern is granted by a permission node or by a purchase, and both are the same question here:
 * {@link WhatTheyOwn} answers it the same way for a border as for a disc, under {@link Surface#kind()}.
 * There is no price in the world's catalogue, because what something costs belongs where things are sold
 * and not where they are described.
 *
 * <p>The words are per face and not one set with the name substituted in. A noun dropped into a sentence
 * reads badly in a language that declines them, and Turkish is one of the two this plugin ships.
 */
@NullMarked
public final class PlotSurfaces {

    /** What a player reads about one face, which is a sentence per face rather than a substituted noun. */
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

    /**
     * Photograph a plot and run something once the picture is on the disk.
     *
     * <p>A seam rather than the snapshot runner itself, because laying a pattern has nothing to do with
     * how a picture is written, and a face that knew would be one nobody can test without a folder.
     *
     * <p>{@code failed} runs when the picture was not written, because the owner has already been told the
     * pattern is being laid and would otherwise wait for a floor that never comes.
     */
    @FunctionalInterface
    public interface Photograph {
        void thenRun(PlotId plot, PlotWorldSpec world, Runnable then, Runnable failed);
    }

    private final PlotOperations operations;
    private final Photograph photograph;
    private final WhatTheyOwn owning;
    private final Messages messages;
    private final Scheduler scheduler;

    /** Every plot of the build a plot belongs to, so a face is laid over the whole of it. */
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

    /**
     * Repaint one face of a plot with the pattern they named.
     *
     * <p>A name this world does not offer is answered by name rather than by a list. An owner who typed one
     * letter wrong wants to see what they typed, and the list is a verb of its own.
     */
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

    /** What this world offers for one face, and which of them this player may lay. */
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

    /**
     * Hand the plan to the queue.
     *
     * <p>Reached two ways: straight through for a face that writes one course of the shell, and from
     * inside the picture for the one face that reaches into ground somebody may have hollowed out.
     */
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

    /** Every pattern a world offers for one face, by name, which is what a suggestion draws. */
    public static List<String> namesIn(PlotWorldSpec world, Surface surface) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(surface, "surface");
        List<String> names = new ArrayList<>();
        for (BlockPattern pattern : world.patternsFor(surface)) {
            names.add(pattern.id());
        }
        return List.copyOf(names);
    }

    /**
     * Whether this player may lay this pattern on this face.
     *
     * <p>Reads the unlock store, so it is only ever called from the async lane.
     */
    private boolean mayLay(Player owner, Surface surface, BlockPattern pattern) {
        return owning.mayUse(
                owner.getUniqueId(), new WhatTheyOwn.OnOffer(surface.kind(), pattern.id(), pattern.permission(), null));
    }

    private static Words wordsFor(Surface surface) {
        return Objects.requireNonNull(WORDS.get(surface), "no words for " + surface);
    }

    /** Say it is done, with the number, because a repaint that changed nothing looks like a refusal. */
    private void told(Player owner, Words words, PlotWorkQueue.Outcome done) {
        messages.send(owner, words.done(), Text.placeholder("changed", String.valueOf(done.blocksChanged())));
    }
}
