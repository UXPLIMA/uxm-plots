package com.uxplima.plots.adapter.inbound.gui;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.Confirmations;
import com.uxplima.plots.adapter.inbound.OwnerGate;
import com.uxplima.plots.adapter.inbound.command.PlotReplies;
import com.uxplima.plots.adapter.outbound.snapshot.PlotSnapshots;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotFlags;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotPanel {

    public static final String MENU = "panel";

    public static final int ROWS = 3;

    private static final String ACTION_SNAPSHOT = "plots:snapshot";
    private static final String ACTION_RESET = "plots:reset";
    private static final String ACTION_FLAGS = "plots:flags";

    private static final String CONDITION_OWNER = "plots:owner";
    private static final String CONDITION_MAY_SET = "plots:may-set";
    private static final String CONDITION_CLAIMED = "plots:claimed";

    private static final String CONDITION_LISTING = "plots:listing";

    private static final String CONDITION_FLAG = "plots:flag";

    private static final String ARGUMENT_FLAG = "flag";

    public record Buttons(
            OwnerGate gate,
            PlotSnapshots snapshots,
            Confirmations confirmations,
            PlotReplies replies,
            Messages messages,
            Scheduler scheduler) {

        public Buttons {
            Objects.requireNonNull(gate, "gate");
            Objects.requireNonNull(snapshots, "snapshots");
            Objects.requireNonNull(confirmations, "confirmations");
            Objects.requireNonNull(replies, "replies");
            Objects.requireNonNull(messages, "messages");
            Objects.requireNonNull(scheduler, "scheduler");
        }
    }

    private final Windows windows;
    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final Buttons buttons;

    private final java.util.function.BiPredicate<com.uxplima.plots.domain.PlotId, PlotFlag> unlockedByLevel;

    public PlotPanel(
            MenuBindings bindings,
            Windows windows,
            PlotRepository plots,
            PlotWorlds worlds,
            Buttons buttons,
            java.util.function.BiPredicate<com.uxplima.plots.domain.PlotId, PlotFlag> unlockedByLevel) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.buttons = Objects.requireNonNull(buttons, "buttons");
        this.unlockedByLevel = Objects.requireNonNull(unlockedByLevel, "unlockedByLevel");
        Objects.requireNonNull(bindings, "bindings");

        bindings.action(
                ACTION_SNAPSHOT,
                context -> onTheirPlot(context, (player, plot, world) -> {
                    buttons.messages()
                            .send(player, Keys.PLOT_SNAPSHOT_TAKING, Text.placeholder("plot", plot.toString()));
                    buttons.snapshots().take(player, plot, world);
                }));
        bindings.action(
                ACTION_RESET,
                context -> onTheirPlot(context, (player, plot, world) -> {
                    buttons.messages().send(player, Keys.PLOT_RESET_STARTED, Text.placeholder("plot", plot.toString()));
                    buttons.snapshots().resetKeepingAPicture(player, plot, world);
                }));
        bindings.action(ACTION_FLAGS, context -> {
            Optional<PlotId> id = idOf(context.context());
            org.bukkit.entity.Player viewer = context.viewer();
            id.ifPresent(plot -> buttons.scheduler()
                    .async(() -> worlds.find(plot.world())
                            .ifPresent(world -> buttons.replies().flags(viewer, plots.find(plot), world))));
        });

        bindings.condition(CONDITION_OWNER, (context, arguments) -> isOwner(context));
        bindings.condition(CONDITION_MAY_SET, (context, arguments) -> maySet(context));
        bindings.condition(
                CONDITION_CLAIMED, (context, arguments) -> plotOf(context).isPresent());
        bindings.condition(CONDITION_FLAG, this::flagIsOn);
        bindings.condition(CONDITION_LISTING, this::listedAs);
    }

    public void open(Player player, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        windows.open(player, MENU, plot);
    }

    private void onTheirPlot(MenuActionContext context, OwnerGate.Allowed verb) {
        Optional<PlotId> id = idOf(context.context());
        org.bukkit.entity.Player viewer = context.viewer();
        id.ifPresent(plot -> buttons.scheduler().async(() -> buttons.gate().run(viewer, plot, verb)));
    }

    private boolean isOwner(MenuContext context) {
        return plotOf(context)
                .map(plot -> plot.isOwner(context.viewer().getUniqueId()))
                .orElse(false);
    }

    private boolean maySet(MenuContext context) {
        return plotOf(context)
                .map(plot -> plot.may(context.viewer().getUniqueId(), TrustGrade.SETTINGS))
                .orElse(false);
    }

    private boolean flagIsOn(MenuContext context, Map<String, String> arguments) {
        Optional<PlotFlag> flag =
                Optional.ofNullable(arguments.get(ARGUMENT_FLAG)).flatMap(PlotFlag::parse);
        Optional<PlotWorldSpec> world = idOf(context).flatMap(id -> worlds.find(id.world()));
        if (flag.isEmpty() || world.isEmpty()) {
            return false;
        }
        return PlotFlags.valueOf(flag.get(), plotOf(context), world.get(), unlockedByLevel);
    }

    private boolean listedAs(MenuContext context, Map<String, String> arguments) {
        String asked = arguments.getOrDefault("value", "").strip();
        return plotOf(context)
                .map(plot -> asked.equals("hidden")
                        ? plot.listing().hidden()
                        : plot.listing().policy().id().equals(asked))
                .orElse(false);
    }

    private Optional<PlotId> idOf(MenuContext context) {
        return context.subjectRaw().filter(PlotId.class::isInstance).map(PlotId.class::cast);
    }

    private Optional<Plot> plotOf(MenuContext context) {
        return idOf(context).flatMap(plots::find);
    }
}
