package com.uxplima.plots.adapter.inbound;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.snapshot.PlotSnapshots;
import com.uxplima.plots.adapter.outbound.snapshot.TemplateFiles;
import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * Keeping a layout under a name, and putting one down on a plot.
 *
 * <p><b>Applying a template takes a picture of the plot first, and waits for it.</b> It is the same rule as
 * a reset and a release, and for the same reason: this writes over everything somebody built, and the only
 * thing standing between a mistyped name and a month of work is a file on the disk. The picture is taken
 * before, not after, because a picture taken after is a picture of the template.
 *
 * <p>The blocks are put down through {@code show}, which shifts the layout onto the target plot's square
 * and onto its floor. So a template saved on a big plot in one world goes down on a small plot in another
 * without anybody working out an offset, and the shifting is argued about in a test rather than on a server.
 */
@NullMarked
public final class PlotTemplates {

    private final TemplateFiles files;
    private final PlotSnapshots snapshots;
    private final PlotOperations operations;
    private final Messages messages;
    private final Scheduler scheduler;
    private final Clock clock;
    private final Logger logger;

    public PlotTemplates(
            TemplateFiles files,
            PlotSnapshots snapshots,
            PlotOperations operations,
            Messages messages,
            Scheduler scheduler,
            Clock clock,
            Logger logger) {
        this.files = Objects.requireNonNull(files, "files");
        this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Read what the operator keeps. */
    public void list(Player asking) {
        Objects.requireNonNull(asking, "asking");
        scheduler.async(() -> {
            List<String> kept = files.all();
            messages.send(asking, Keys.PLOT_TEMPLATE_HEADER);
            if (kept.isEmpty()) {
                messages.send(asking, Keys.PLOT_TEMPLATE_NONE);
                return;
            }
            for (String name : kept) {
                messages.send(asking, Keys.PLOT_TEMPLATE_LINE, Text.placeholder("name", name));
            }
        });
    }

    /** Keep the plot somebody is standing on, under a name. */
    public void save(Player keeper, PlotId plot, PlotWorldSpec world, String name) {
        Objects.requireNonNull(keeper, "keeper");
        Objects.requireNonNull(name, "name");
        if (!TemplateFiles.isAName(name)) {
            messages.send(keeper, Keys.PLOT_TEMPLATE_BAD_NAME, Text.placeholder("input", name));
            return;
        }
        operations.snapshot(plot, world, taken -> write(keeper, plot, name, taken), outcome -> {
            if (!outcome.finished()) {
                messages.send(keeper, Keys.PLOT_TEMPLATE_FAILED);
            }
        });
    }

    /**
     * Put a template down on a plot.
     *
     * <p>The picture comes first and the blocks only go down once it is written. A template applied over a
     * build that could not be photographed is a build nobody can get back, and the operator would believe
     * there was a copy.
     */
    public void apply(Player asking, PlotId plot, PlotWorldSpec world, String name) {
        Objects.requireNonNull(asking, "asking");
        Objects.requireNonNull(name, "name");
        scheduler.async(() -> {
            BlockSnapshot layout;
            try {
                layout = files.read(name).orElse(null);
            } catch (IOException unreadable) {
                logger.warn("event=template_unreadable name={}", name, unreadable);
                messages.send(asking, Keys.PLOT_TEMPLATE_FAILED);
                return;
            }
            if (layout == null) {
                messages.send(asking, Keys.PLOT_TEMPLATE_NO_SUCH, Text.placeholder("input", name));
                return;
            }
            messages.send(asking, Keys.PLOT_TEMPLATE_APPLYING, Text.placeholder("name", name));
            // The picture first, and the blocks inside what runs when it is written. A template applied
            // beside a picture rather than after it is a build lost the first time a disk is full.
            // Told when the picture fails too, or the owner waits on "applying" for a template never laid.
            Runnable failed = () -> messages.send(asking, Keys.PLOT_TEMPLATE_FAILED);
            snapshots.takeQuietly(plot, world, () -> putDown(asking, plot, world, layout), failed);
        });
    }

    /**
     * Put this world's starter layout on a plot somebody has just claimed.
     *
     * <p>Quiet: the person who claimed a plot asked for a plot, and a line about a template is a line
     * about the plugin's machinery rather than about anything they did.
     *
     * <p>A world that names no starter does nothing, which is every world until an operator writes one.
     * A world naming a layout that has since been deleted also does nothing, and says so in the console:
     * a claim is not the moment to refuse somebody a plot because a file is missing.
     *
     * <p>The plot is photographed first, like everything else here that writes over blocks, and it is not
     * a formality. A plot somebody abandoned and somebody else has just claimed still has the last
     * owner's build on it.
     */
    public void startOff(PlotId plot, PlotWorldSpec world) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(world, "world");

        String name = world.starter().orElse(null);
        if (name == null) {
            return;
        }
        scheduler.async(() -> {
            BlockSnapshot layout;
            try {
                layout = files.read(name).orElse(null);
            } catch (IOException unreadable) {
                logger.warn("event=starter_unreadable world={} name={}", world.world(), name, unreadable);
                return;
            }
            if (layout == null) {
                logger.warn("event=starter_missing world={} name={}", world.world(), name);
                return;
            }
            // Nobody to tell: the console already has the line that says why the picture failed.
            snapshots.takeQuietly(plot, world, () -> putDownQuietly(plot, world, layout), () -> {});
        });
    }

    /** The same laying down with nobody to tell, which a starter layout is. */
    private void putDownQuietly(PlotId plot, PlotWorldSpec world, BlockSnapshot layout) {
        operations.show(plot, world, layout, outcome -> {
            if (!outcome.finished()) {
                logger.warn("event=starter_unfinished plot={}", plot);
            }
        });
    }

    /** Write the file, then say it is kept. */
    private void write(Player keeper, PlotId plot, String name, BlockSnapshot taken) {
        scheduler.async(() -> {
            try {
                files.save(name, plot, taken, clock.instant());
                messages.send(keeper, Keys.PLOT_TEMPLATE_SAVED, Text.placeholder("name", name));
            } catch (IOException unwritable) {
                logger.warn("event=template_unwritable name={}", name, unwritable);
                messages.send(keeper, Keys.PLOT_TEMPLATE_FAILED);
            }
        });
    }

    /** Shift the layout onto this plot and lay it down. */
    private void putDown(Player asking, PlotId plot, PlotWorldSpec world, BlockSnapshot layout) {
        Optional<Integer> started = operations.show(plot, world, layout, outcome -> {
            if (!outcome.finished()) {
                messages.send(asking, Keys.PLOT_TEMPLATE_FAILED);
                return;
            }
            messages.send(
                    asking,
                    Keys.PLOT_TEMPLATE_APPLIED,
                    Text.placeholder("changed", String.valueOf(outcome.blocksChanged())));
        });
        if (started.isEmpty()) {
            messages.send(asking, Keys.PLOT_TEMPLATE_FAILED);
        }
    }
}
