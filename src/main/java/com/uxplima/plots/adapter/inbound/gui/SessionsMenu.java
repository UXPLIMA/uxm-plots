package com.uxplima.plots.adapter.inbound.gui;

import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlotReplies;
import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.application.BuildSessions;
import com.uxplima.plots.domain.BuildSession;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class SessionsMenu {

    public static final String MENU = "sessions";

    public static final int ROWS = 6;

    public static final String LIST = "plots:sessions";

    private static final String ACTION_JOIN = "plots:session-join";

    private static final String CONDITION_EMPTY = "plots:sessions-empty";

    private static final String PLACEHOLDER_PLOT = "session_plot";
    private static final String PLACEHOLDER_OWNER = "session_owner";
    private static final String PLACEHOLDER_LEFT = "session_left";
    private static final String PLACEHOLDER_GUESTS = "session_guests";
    private static final String PLACEHOLDER_COUNT = "sessions_open";

    private final Windows windows;
    private final BuildSessions sessions;
    private final PlotReplies replies;
    private final PlotTravel travel;
    private final Scheduler scheduler;
    private final Clock clock;

    public SessionsMenu(
            MenuBindings bindings,
            Windows windows,
            BuildSessions sessions,
            PlotReplies replies,
            PlotTravel travel,
            Scheduler scheduler,
            Function<UUID, String> names,
            Function<PlotId, String> titles,
            Clock clock) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.replies = Objects.requireNonNull(replies, "replies");
        this.travel = Objects.requireNonNull(travel, "travel");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(bindings, "bindings");
        Function<UUID, String> directory = Objects.requireNonNull(names, "names");
        Objects.requireNonNull(titles, "titles");

        bindings.list(LIST, context -> sessions.allOpen());
        bindings.action(ACTION_JOIN, this::join);
        bindings.condition(
                CONDITION_EMPTY, (context, arguments) -> sessions.allOpen().isEmpty());
        bindings.placeholder(
                PLACEHOLDER_PLOT,
                context -> sessionOf(context)
                        .map(session -> titles.apply(session.plot()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_OWNER,
                context -> sessionOf(context)
                        .map(session -> directory.apply(session.owner()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_LEFT,
                context -> sessionOf(context).map(this::minutesLeft).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_GUESTS,
                context -> sessionOf(context)
                        .map(session -> String.valueOf(session.guests().size()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_COUNT, context -> String.valueOf(sessions.allOpen().size()));
    }

    public void open(Player player) {
        Objects.requireNonNull(player, "player");
        windows.open(player, MENU, null);
    }

    private void join(MenuActionContext context) {
        Player viewer = context.viewer();
        BuildSession session = context.entry(BuildSession.class);
        viewer.closeInventory();
        scheduler.async(() -> {
            BuildSessions.Outcome outcome = sessions.join(viewer.getUniqueId(), session.plot());
            replies.session(viewer, outcome);
            if (outcome instanceof BuildSessions.Outcome.Joined) {
                travel.goToPlot(viewer, session.plot());
            }
        });
    }

    private String minutesLeft(BuildSession session) {
        Duration left = Duration.between(clock.instant(), session.opened().plus(session.length()));
        return String.valueOf(Math.max(0L, left.toMinutes()));
    }

    private static Optional<BuildSession> sessionOf(MenuContext context) {
        return context.entry().filter(BuildSession.class::isInstance).map(BuildSession.class::cast);
    }
}
