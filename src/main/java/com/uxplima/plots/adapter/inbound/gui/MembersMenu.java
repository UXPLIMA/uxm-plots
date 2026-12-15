package com.uxplima.plots.adapter.inbound.gui;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlotReplies;
import com.uxplima.plots.application.BanFromPlot;
import com.uxplima.plots.application.BuildSessions;
import com.uxplima.plots.application.GrantTrust;
import com.uxplima.plots.application.LiftBan;
import com.uxplima.plots.application.RevokeTrust;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.BuildSession;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.runtime.MenuControl;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class MembersMenu {

    public static final String MENU = "members";

    public static final int ROWS = 6;

    public static final String LIST = "plots:members";

    private static final String ACTION_OPEN = "plots:members-window";

    private static final String ACTION_MEMBER = "plots:member-open";
    private static final String ACTION_LIFT = "plots:ban-lift";

    private static final String ACTION_SESSION_OPEN = "plots:session-open";

    private static final String ACTION_SESSION_CLOSE = "plots:session-close";

    private static final String CONDITION_EMPTY = "plots:members-empty";

    private static final String PLACEHOLDER_NAME = "member_name";
    private static final String PLACEHOLDER_KIND = "member_kind";
    private static final String PLACEHOLDER_GRADES = "member_grades";

    private static final String PLACEHOLDER_SESSION = "plot_session";

    private static final String PLACEHOLDER_SESSION_LEFT = "plot_session_left";

    private static final String SESSION_OPEN = "open";
    private static final String SESSION_CLOSED = "closed";

    private static final String KIND_MEMBER = "member";
    private static final String KIND_BANNED = "banned";

    public record Row(PlotId plot, UUID player, Set<TrustGrade> grades, boolean banned) {

        public Row {
            Objects.requireNonNull(plot, "plot");
            Objects.requireNonNull(player, "player");
            grades = Set.copyOf(Objects.requireNonNull(grades, "grades"));
        }
    }

    public record Verbs(GrantTrust grant, RevokeTrust revoke, BanFromPlot ban, LiftBan lift, PlotReplies replies) {

        public Verbs {
            Objects.requireNonNull(grant, "grant");
            Objects.requireNonNull(revoke, "revoke");
            Objects.requireNonNull(ban, "ban");
            Objects.requireNonNull(lift, "lift");
            Objects.requireNonNull(replies, "replies");
        }
    }

    private final Windows windows;
    private final PlotRepository plots;
    private final Verbs verbs;
    private final BuildSessions sessions;
    private final Scheduler scheduler;
    private final Clock clock;

    public MembersMenu(
            MenuBindings bindings,
            Windows windows,
            PlotRepository plots,
            Verbs verbs,
            BuildSessions sessions,
            Scheduler scheduler,
            Function<UUID, String> names,
            Clock clock) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.verbs = Objects.requireNonNull(verbs, "verbs");
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(bindings, "bindings");
        Function<UUID, String> directory = Objects.requireNonNull(names, "names");

        bindings.list(LIST, context -> idOf(context).map(this::rowsOf).orElse(List.of()));
        bindings.condition(
                CONDITION_EMPTY,
                (context, arguments) ->
                        idOf(context).map(this::rowsOf).orElse(List.of()).isEmpty());
        bindings.action(ACTION_OPEN, context -> idOf(context.context()).ifPresent(id -> open(context.viewer(), id)));
        bindings.action(ACTION_MEMBER, context -> {
            Row row = context.entry(Row.class);
            if (!row.banned()) {
                windows.open(context.viewer(), MemberMenu.MENU, row);
            }
        });
        bindings.action(ACTION_LIFT, this::lift);
        bindings.action(ACTION_SESSION_OPEN, this::openSession);
        bindings.action(ACTION_SESSION_CLOSE, this::closeSession);
        bindings.placeholder(
                PLACEHOLDER_SESSION,
                context -> idOf(context).flatMap(sessions::running).isPresent() ? SESSION_OPEN : SESSION_CLOSED);
        bindings.placeholder(
                PLACEHOLDER_SESSION_LEFT,
                context -> idOf(context)
                        .flatMap(sessions::running)
                        .map(this::minutesLeft)
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_NAME,
                context -> aboutWhom(context)
                        .map(row -> directory.apply(row.player()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_KIND,
                context -> rowOf(context)
                        .map(row -> row.banned() ? KIND_BANNED : KIND_MEMBER)
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_GRADES,
                context -> rowOf(context)
                        .map(row -> verbs.replies().gradeWords(context.viewer(), row.grades()))
                        .orElse(""));
    }

    public void open(Player player, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        windows.open(player, MENU, plot);
    }

    private List<Row> rowsOf(PlotId id) {
        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return List.of();
        }
        List<Row> rows = new ArrayList<>();
        for (Map.Entry<UUID, Set<TrustGrade>> member : held.get().members().entrySet()) {
            rows.add(new Row(id, member.getKey(), member.getValue(), false));
        }
        for (UUID banned : held.get().banned()) {
            rows.add(new Row(id, banned, Set.of(), true));
        }
        return List.copyOf(rows);
    }

    private void lift(MenuActionContext context) {
        Player viewer = context.viewer();
        Row row = context.entry(Row.class);
        if (!row.banned()) {
            return;
        }
        MenuControl control = context.control();
        scheduler.async(() -> {
            verbs.replies().lifted(viewer, verbs.lift().run(viewer.getUniqueId(), row.plot(), row.player()));
            scheduler.entity(viewer, control::refresh);
        });
    }

    private void openSession(MenuActionContext context) {
        Player viewer = context.viewer();
        Optional<PlotId> id = idOf(context.context());
        MenuControl control = context.control();
        long minutes;
        try {
            minutes = Long.parseLong(context.arg().trim());
        } catch (NumberFormatException notANumber) {
            return;
        }
        if (id.isEmpty() || minutes < 1L) {
            return;
        }
        Duration length = Duration.ofMinutes(minutes);
        scheduler.async(() -> {
            verbs.replies().session(viewer, sessions.open(viewer.getUniqueId(), id.get(), length));
            scheduler.entity(viewer, control::refresh);
        });
    }

    private void closeSession(MenuActionContext context) {
        Player viewer = context.viewer();
        MenuControl control = context.control();
        idOf(context.context())
                .ifPresent(id -> scheduler.async(() -> {
                    verbs.replies().session(viewer, sessions.close(viewer.getUniqueId(), id));
                    scheduler.entity(viewer, control::refresh);
                }));
    }

    private String minutesLeft(BuildSession session) {
        return String.valueOf(Math.max(
                0L,
                Duration.between(clock.instant(), session.opened().plus(session.length()))
                        .toMinutes()));
    }

    private static Optional<Row> rowOf(MenuContext context) {
        return context.entry().filter(Row.class::isInstance).map(Row.class::cast);
    }

    private static Optional<Row> aboutWhom(MenuContext context) {
        return rowOf(context)
                .or(() -> context.subjectRaw().filter(Row.class::isInstance).map(Row.class::cast));
    }

    private static Optional<PlotId> idOf(MenuContext context) {
        return context.subjectRaw().filter(PlotId.class::isInstance).map(PlotId.class::cast);
    }
}
