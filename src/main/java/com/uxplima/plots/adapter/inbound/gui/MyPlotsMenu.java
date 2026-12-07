package com.uxplima.plots.adapter.inbound.gui;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

/**
 * The plots a player owns, which is {@code menus/mine.conf}.
 *
 * <p>{@code /plot home 2} asks a player to remember which of their plots is the second. Here each one is
 * drawn with its name and where it is, a left click goes there and a right click opens its panel. The panel
 * opened from here is about a plot the player is not standing on, so it offers only what can be done from
 * afar: every button that changes the plot asks its player to go there first.
 */
@NullMarked
public final class MyPlotsMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "mine";

    /** The rows the window falls back to when its file names none. */
    public static final int ROWS = 6;

    /** The list a file lays the plots out in. */
    public static final String LIST = "plots:mine";

    private static final String ACTION_GO = "plots:mine-go";
    private static final String ACTION_PANEL = "plots:mine-panel";
    private static final String CONDITION_EMPTY = "plots:mine-empty";

    private final PlotRepository plots;
    private final PlotTravel travel;
    private final PanelOpener panel;
    private final Scheduler scheduler;

    /** What each viewer's list last held, which the empty tile reads on the viewer's thread. */
    private final Map<UUID, Integer> lastCount = new ConcurrentHashMap<>();

    /** Open a plot's panel, which the plugin's panel does. */
    @FunctionalInterface
    public interface PanelOpener {
        void open(Player player, PlotId plot);
    }

    public MyPlotsMenu(
            MenuBindings bindings, PlotRepository plots, PlotTravel travel, PanelOpener panel, Scheduler scheduler) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.travel = Objects.requireNonNull(travel, "travel");
        this.panel = Objects.requireNonNull(panel, "panel");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        Objects.requireNonNull(bindings, "bindings");

        bindings.list(LIST, this::read);
        bindings.action(ACTION_GO, this::go);
        bindings.action(ACTION_PANEL, this::openPanel);
        bindings.condition(
                CONDITION_EMPTY,
                (context, arguments) -> lastCount.getOrDefault(context.viewer().getUniqueId(), 0) == 0);
    }

    private List<PlotId> read(MenuContext context) {
        Player viewer = context.viewer();
        List<PlotId> owned =
                plots.ownedBy(viewer.getUniqueId()).stream().map(Plot::id).toList();
        lastCount.put(viewer.getUniqueId(), owned.size());
        return owned;
    }

    /** Go there. The store is read on the async lane, which is where the travel expects to be asked. */
    private void go(MenuActionContext context) {
        Player viewer = context.viewer();
        plotOf(context.context()).ifPresent(plot -> {
            viewer.closeInventory();
            scheduler.async(() -> travel.goToPlot(viewer, plot));
        });
    }

    private void openPanel(MenuActionContext context) {
        Player viewer = context.viewer();
        plotOf(context.context()).ifPresent(plot -> panel.open(viewer, plot));
    }

    /** Forget a player who has left, so the map holds only the people online. */
    public void forget(UUID player) {
        lastCount.remove(player);
    }

    private static Optional<PlotId> plotOf(MenuContext context) {
        return context.entry().filter(PlotId.class::isInstance).map(PlotId.class::cast);
    }
}
