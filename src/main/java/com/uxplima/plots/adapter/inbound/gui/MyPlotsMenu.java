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

@NullMarked
public final class MyPlotsMenu {

    public static final String MENU = "mine";

    public static final int ROWS = 6;

    public static final String LIST = "plots:mine";

    private static final String ACTION_GO = "plots:mine-go";
    private static final String ACTION_PANEL = "plots:mine-panel";
    private static final String CONDITION_EMPTY = "plots:mine-empty";

    private final PlotRepository plots;
    private final PlotTravel travel;
    private final PanelOpener panel;
    private final Scheduler scheduler;

    private final Map<UUID, Integer> lastCount = new ConcurrentHashMap<>();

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

    public void forget(UUID player) {
        lastCount.remove(player);
    }

    private static Optional<PlotId> plotOf(MenuContext context) {
        return context.entry().filter(PlotId.class::isInstance).map(PlotId.class::cast);
    }
}
