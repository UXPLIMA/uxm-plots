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
            snapshots.takeQuietly(plot, world, () -> putDown(asking, plot, world, layout));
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
