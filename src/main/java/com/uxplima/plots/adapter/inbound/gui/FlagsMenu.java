package com.uxplima.plots.adapter.inbound.gui;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiPredicate;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlotReplies;
import com.uxplima.plots.application.SetFlag;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotFlags;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.runtime.MenuControl;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class FlagsMenu {

    public static final String MENU = "flags";

    public static final int ROWS = 6;

    public static final String LIST = "plots:flags";

    private static final String ACTION_OPEN = "plots:flags-window";

    private static final String ACTION_THROW = "plots:flag-throw";
    private static final String ACTION_CLEAR = "plots:flag-clear";

    private static final String PLACEHOLDER_FLAG = "flag_name";

    private static final String PLACEHOLDER_DESCRIPTION = "flag_description";

    private static final String PLACEHOLDER_KEY = "flag_key";

    private static final String PLACEHOLDER_STATE = "flag_state";

    private static final String PLACEHOLDER_ICON = "flag_icon";

    private static final String FALLBACK_ICON = "LEVER";

    private static final String PLACEHOLDER_ON = "flag_on";

    private static final String STATE_ON = "on";

    private static final String STATE_OFF = "off";
    private static final String STATE_LOCKED = "locked";

    private final Windows windows;
    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final SetFlag setting;
    private final PlotReplies replies;
    private final Scheduler scheduler;
    private final BiPredicate<PlotId, PlotFlag> unlockedByLevel;

    public FlagsMenu(
            MenuBindings bindings,
            Windows windows,
            PlotRepository plots,
            PlotWorlds worlds,
            SetFlag setting,
            PlotReplies replies,
            Scheduler scheduler,
            BiPredicate<PlotId, PlotFlag> unlockedByLevel) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.setting = Objects.requireNonNull(setting, "setting");
        this.replies = Objects.requireNonNull(replies, "replies");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.unlockedByLevel = Objects.requireNonNull(unlockedByLevel, "unlockedByLevel");
        Objects.requireNonNull(bindings, "bindings");

        bindings.list(LIST, context -> List.of(PlotFlag.values()));
        bindings.action(ACTION_OPEN, context -> idOf(context.context()).ifPresent(id -> open(context.viewer(), id)));
        bindings.action(ACTION_THROW, context -> change(context, false));
        bindings.action(ACTION_CLEAR, context -> change(context, true));
        bindings.placeholder(
                PLACEHOLDER_FLAG,
                context -> flagOf(context)
                        .map(flag -> replies.flagName(context.viewer(), flag))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_DESCRIPTION,
                context -> flagOf(context)
                        .map(flag -> replies.flagDescription(context.viewer(), flag))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_KEY, context -> flagOf(context).map(PlotFlag::key).orElse(""));
        bindings.placeholder(PLACEHOLDER_STATE, this::state);
        bindings.placeholder(
                PLACEHOLDER_ICON,
                context -> flagOf(context)
                        .map(flag -> context.localPlaceholders().getOrDefault("icon-" + flag.key(), FALLBACK_ICON))
                        .orElse(FALLBACK_ICON));
        bindings.placeholder(PLACEHOLDER_ON, context -> String.valueOf(STATE_ON.equals(state(context))));
    }

    public void open(Player player, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        windows.open(player, MENU, plot);
    }

    private void change(MenuActionContext context, boolean clear) {
        Player viewer = context.viewer();
        PlotFlag flag = context.entry(PlotFlag.class);
        Optional<PlotId> id = idOf(context.context());
        MenuControl control = context.control();
        if (id.isEmpty()) {
            return;
        }
        PlotId plot = id.get();
        boolean now = isOn(flag, context.context());
        scheduler.async(() -> worlds.find(plot.world()).ifPresent(world -> {
            SetFlag.Outcome outcome = setting.run(viewer.getUniqueId(), plot, flag, clear ? null : !now);
            replies.flagSet(viewer, outcome, world);
            scheduler.entity(viewer, control::refresh);
        }));
    }

    private String state(MenuContext context) {
        Optional<PlotFlag> flag = flagOf(context);
        Optional<PlotId> id = idOf(context);
        if (flag.isEmpty() || id.isEmpty()) {
            return "";
        }
        Optional<PlotWorldSpec> world = worlds.find(id.get().world());
        if (world.isPresent() && world.get().isLocked(flag.get()) && !unlockedByLevel.test(id.get(), flag.get())) {
            return STATE_LOCKED;
        }
        return isOn(flag.get(), context) ? STATE_ON : STATE_OFF;
    }

    private boolean isOn(PlotFlag flag, MenuContext context) {
        Optional<PlotId> id = idOf(context);
        Optional<PlotWorldSpec> world = id.flatMap(plot -> worlds.find(plot.world()));
        if (world.isEmpty()) {
            return flag.shippedDefault();
        }
        Optional<Plot> plot = id.flatMap(plots::find);
        return PlotFlags.valueOf(flag, plot, world.get(), unlockedByLevel);
    }

    private static Optional<PlotFlag> flagOf(MenuContext context) {
        return context.entry().filter(PlotFlag.class::isInstance).map(PlotFlag.class::cast);
    }

    private static Optional<PlotId> idOf(MenuContext context) {
        return context.subjectRaw().filter(PlotId.class::isInstance).map(PlotId.class::cast);
    }
}
