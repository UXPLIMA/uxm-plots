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
            Runnable failed = () -> messages.send(asking, Keys.PLOT_TEMPLATE_FAILED);
            snapshots.takeQuietly(plot, world, () -> putDown(asking, plot, world, layout), failed);
        });
    }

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
            snapshots.takeQuietly(plot, world, () -> putDownQuietly(plot, world, layout), () -> {});
        });
    }

    private void putDownQuietly(PlotId plot, PlotWorldSpec world, BlockSnapshot layout) {
        operations.show(plot, world, layout, outcome -> {
            if (!outcome.finished()) {
                logger.warn("event=starter_unfinished plot={}", plot);
            }
        });
    }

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
