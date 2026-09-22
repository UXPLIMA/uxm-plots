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
 * <p><b>No picture is taken first, and that is deliberate.</b> The five verbs that photograph a plot are
 * the five that write over what somebody built. These write one course and leave everything standing on it
 * exactly where it is, so a pattern laid by mistake is undone by laying the old one again, and a snapshot
 * per repaint would fill an operator's disk with pictures of the same build.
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
            Surface.BORDER,
            new Words(
                    Keys.PLOT_BORDER_UNKNOWN,
                    Keys.PLOT_BORDER_LOCKED,
                    Keys.PLOT_BORDER_LAYING,
                    Keys.PLOT_BORDER_DONE,
                    Keys.PLOT_BORDER_NONE,
                    Keys.PLOT_BORDER_ROW,
                    Keys.PLOT_BORDER_ROW_LOCKED));

    private final PlotOperations operations;
    private final WhatTheyOwn owning;
    private final Messages messages;
    private final Scheduler scheduler;

    public PlotSurfaces(PlotOperations operations, WhatTheyOwn owning, Messages messages, Scheduler scheduler) {
        this.operations = Objects.requireNonNull(operations, "operations");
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
            operations.setSurface(
                    plot, world, surface, pattern.sequence(), pattern.tile(), done -> told(owner, words, done));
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
