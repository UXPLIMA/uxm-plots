package com.uxplima.plots.adapter.inbound.gui;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.Confirmations;
import com.uxplima.plots.adapter.inbound.OwnerGate;
import com.uxplima.plots.adapter.inbound.command.PlayerDirectory;
import com.uxplima.plots.adapter.inbound.command.PlotReplies;
import com.uxplima.plots.adapter.outbound.snapshot.PlotSnapshots;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotFlags;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * The panel a player opens on the plot they are standing on, which is {@code menus/panel.conf}.
 *
 * <p>Nothing about the window is decided here. The file says how many rows, where each button sits, what it
 * is drawn with, what it says and what a click does. What is left is what a file cannot answer: whose plot
 * this is, what it is called, what a flag is on it, and whether the player looking at it may press a given
 * button.
 *
 * <p>The subject of the window is the plot's id. Everything is read from it at the moment the window is
 * drawn rather than captured when it opens, so a panel that is still open after somebody was trusted shows
 * that on the next redraw.
 */
@NullMarked
public final class PlotPanel {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "panel";

    /** The rows the panel falls back to when its file names none. */
    public static final int ROWS = 3;

    private static final String ACTION_SNAPSHOT = "plots:snapshot";
    private static final String ACTION_RESET = "plots:reset";
    private static final String ACTION_FLAGS = "plots:flags";

    private static final String CONDITION_OWNER = "plots:owner";
    private static final String CONDITION_MAY_SET = "plots:may-set";
    private static final String CONDITION_CLAIMED = "plots:claimed";
    private static final String CONDITION_FLAG = "plots:flag";

    private static final String PLACEHOLDER_ID = "plot_id";
    private static final String PLACEHOLDER_OWNER = "plot_owner";
    private static final String PLACEHOLDER_NAME = "plot_name";
    private static final String PLACEHOLDER_MEMBERS = "plot_members";
    private static final String PLACEHOLDER_BANNED = "plot_banned";
    private static final String PLACEHOLDER_WORLD = "plot_world";

    /** What a flag condition is asked about, as the file writes it: {@code plots:flag flag=pvp}. */
    private static final String ARGUMENT_FLAG = "flag";

    private static final String NOBODY = "0";

    /**
     * What a button reaches for.
     *
     * <p>Every one of these is the same object the command uses. A button that went through its own copy of
     * the ownership check would be a second answer to one question, and the copy that drifts is the one
     * nobody reads.
     */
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

    public PlotPanel(
            MenuBindings bindings,
            Windows windows,
            PlotRepository plots,
            PlotWorlds worlds,
            PlayerDirectory names,
            Buttons buttons) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.buttons = Objects.requireNonNull(buttons, "buttons");
        Objects.requireNonNull(bindings, "bindings");
        // Captured rather than held as a field: it is read in one placeholder and nowhere else, and a
        // field nothing else reads is a field the next reader has to go looking for.
        PlayerDirectory directory = Objects.requireNonNull(names, "names");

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
                    if (!buttons.confirmations().confirmed(player.getUniqueId(), "reset:" + plot)) {
                        buttons.messages()
                                .send(player, Keys.PLOT_RESET_ASK, Text.placeholder("command", "/plot reset"));
                        return;
                    }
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

        bindings.placeholder(
                PLACEHOLDER_ID, context -> idOf(context).map(PlotId::toString).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_WORLD, context -> idOf(context).map(PlotId::world).orElse(""));
        // The name comes out of the server's own cache of players it has seen, which is a map read. It is
        // not a network call: this is drawn on the viewer's region thread and a lookup that went out to the
        // internet would stop it.
        bindings.placeholder(
                PLACEHOLDER_OWNER,
                context ->
                        plotOf(context).map(plot -> directory.of(plot.owner())).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_NAME,
                context -> plotOf(context)
                        .flatMap(Plot::displayName)
                        .map(PlotName::value)
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_MEMBERS,
                context -> plotOf(context)
                        .map(plot -> String.valueOf(plot.members().size()))
                        .orElse(NOBODY));
        bindings.placeholder(
                PLACEHOLDER_BANNED,
                context -> plotOf(context)
                        .map(plot -> String.valueOf(plot.banned().size()))
                        .orElse(NOBODY));
    }

    /** Show the panel for one plot. */
    public void open(Player player, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        windows.open(player, MENU, plot);
    }

    /**
     * Run a button's work on the plot the window is about, through the same gate the command uses.
     *
     * <p>A click arrives on the viewer's own thread and the gate reads the storage, so it goes on the async
     * lane first. The window is not closed: a player who was refused is still looking at the panel, which
     * is where they were.
     */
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

    /**
     * Whether a flag is on here, which is what draws a switch as on or off.
     *
     * <p>A file that names no flag, or one that does not exist, reads as off rather than throwing. A window
     * is a file an operator edits on a live server, and a typo there should cost one tile.
     */
    private boolean flagIsOn(MenuContext context, Map<String, String> arguments) {
        Optional<PlotFlag> flag =
                Optional.ofNullable(arguments.get(ARGUMENT_FLAG)).flatMap(PlotFlag::parse);
        Optional<PlotWorldSpec> world = idOf(context).flatMap(id -> worlds.find(id.world()));
        if (flag.isEmpty() || world.isEmpty()) {
            return false;
        }
        return PlotFlags.valueOf(flag.get(), plotOf(context), world.get());
    }

    private Optional<PlotId> idOf(MenuContext context) {
        return context.subjectRaw().filter(PlotId.class::isInstance).map(PlotId.class::cast);
    }

    private Optional<Plot> plotOf(MenuContext context) {
        return idOf(context).flatMap(plots::find);
    }
}
