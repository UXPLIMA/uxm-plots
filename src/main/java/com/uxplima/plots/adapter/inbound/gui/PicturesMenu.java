package com.uxplima.plots.adapter.inbound.gui;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.OwnerGate;
import com.uxplima.plots.adapter.outbound.ReadableDates;
import com.uxplima.plots.adapter.outbound.snapshot.PlotSnapshots;
import com.uxplima.plots.adapter.outbound.snapshot.SnapshotFiles;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PicturesMenu {

    public static final String MENU = "pictures";

    public static final int ROWS = 6;

    public static final String LIST = "plots:pictures";

    private static final String ACTION_OPEN = "plots:pictures-window";

    private static final String ACTION_TAKE = "plots:picture-take";
    private static final String ACTION_RESTORE = "plots:picture-restore";
    private static final String CONDITION_EMPTY = "plots:pictures-empty";

    private static final String PLACEHOLDER_WHEN = "picture_when";
    private static final String PLACEHOLDER_KIND = "picture_kind";
    private static final String PLACEHOLDER_SIZE = "picture_size";
    private static final String PLACEHOLDER_NAME = "picture_name";

    private static final String PLACEHOLDER_ICON = "picture_icon";

    private static final String FALLBACK_ICON = "PAINTING";

    private final Windows windows;
    private final OwnerGate gate;
    private final PlotSnapshots snapshots;
    private final Messages messages;
    private final Scheduler scheduler;

    private final Map<PlotId, List<SnapshotFiles.Stored>> lastRead = new ConcurrentHashMap<>();

    public PicturesMenu(
            MenuBindings bindings,
            Windows windows,
            OwnerGate gate,
            PlotSnapshots snapshots,
            Messages messages,
            Scheduler scheduler) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.gate = Objects.requireNonNull(gate, "gate");
        this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        Objects.requireNonNull(bindings, "bindings");

        bindings.list(LIST, this::read);
        bindings.action(
                ACTION_OPEN, context -> plotOf(context.context()).ifPresent(plot -> open(context.viewer(), plot)));
        bindings.action(ACTION_TAKE, this::take);
        bindings.action(ACTION_RESTORE, this::restore);
        bindings.condition(
                CONDITION_EMPTY,
                (context, arguments) -> plotOf(context)
                        .map(plot -> lastRead.getOrDefault(plot, List.of()).isEmpty())
                        .orElse(true));
        bindings.placeholder(
                PLACEHOLDER_WHEN,
                context -> pictureOf(context)
                        .map(picture -> ReadableDates.moment(
                                picture.takenAt(), messages.localeOf(context.viewer()), ZoneId.systemDefault()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_KIND,
                context ->
                        pictureOf(context).map(picture -> picture.kind().id()).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_SIZE,
                context -> pictureOf(context)
                        .map(picture -> PlotSnapshots.size(picture.bytes()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_ICON,
                context -> pictureOf(context)
                        .map(picture -> context.localPlaceholders()
                                .getOrDefault("icon-" + picture.kind().id(), FALLBACK_ICON))
                        .orElse(FALLBACK_ICON));
        bindings.placeholder(
                PLACEHOLDER_NAME,
                context -> pictureOf(context).map(SnapshotFiles.Stored::name).orElse(""));
    }

    public void open(Player player, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        windows.open(player, MENU, plot);
    }

    private List<SnapshotFiles.Stored> read(MenuContext context) {
        Optional<PlotId> plot = plotOf(context);
        if (plot.isEmpty()) {
            return List.of();
        }
        List<SnapshotFiles.Stored> held = snapshots.pictures(plot.get());
        lastRead.put(plot.get(), held);
        return held;
    }

    private void take(MenuActionContext context) {
        Player viewer = context.viewer();
        plotOf(context.context()).ifPresent(plot -> {
            viewer.closeInventory();
            scheduler.async(() -> gate.run(viewer, plot, (player, id, world) -> {
                messages.send(player, Keys.PLOT_SNAPSHOT_TAKING, Text.placeholder("plot", id.toString()));
                snapshots.take(player, id, world);
            }));
        });
    }

    private void restore(MenuActionContext context) {
        Player viewer = context.viewer();
        Optional<PlotId> plot = plotOf(context.context());
        Optional<SnapshotFiles.Stored> picture = pictureOf(context.context());
        if (plot.isEmpty() || picture.isEmpty()) {
            return;
        }
        String name = picture.get().name();
        viewer.closeInventory();
        scheduler.async(() -> gate.run(
                viewer,
                plot.get(),
                (player, id, world) -> snapshots.restore(player, id, world, name, asked -> true, "")));
    }

    private static Optional<PlotId> plotOf(MenuContext context) {
        return context.subjectRaw().filter(PlotId.class::isInstance).map(PlotId.class::cast);
    }

    private static Optional<SnapshotFiles.Stored> pictureOf(MenuContext context) {
        return context.entry().filter(SnapshotFiles.Stored.class::isInstance).map(SnapshotFiles.Stored.class::cast);
    }
}
