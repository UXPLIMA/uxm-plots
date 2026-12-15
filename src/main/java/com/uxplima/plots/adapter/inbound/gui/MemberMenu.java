package com.uxplima.plots.adapter.inbound.gui;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.bukkit.entity.Player;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.runtime.MenuControl;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class MemberMenu {

    public static final String MENU = "member";

    public static final int ROWS = 3;

    private static final String ACTION_GRADE = "plots:grade";
    private static final String ACTION_REMOVE = "plots:member-remove";
    private static final String ACTION_BAN = "plots:member-ban";

    private static final String PLACEHOLDER_BUILD = "grade_build";

    private static final String PLACEHOLDER_INTERACT = "grade_interact";
    private static final String PLACEHOLDER_CONTAINER = "grade_container";
    private static final String PLACEHOLDER_SETTINGS = "grade_settings";

    private static final String ON = "on";
    private static final String OFF = "off";

    private final Windows windows;
    private final PlotRepository plots;
    private final MembersMenu.Verbs verbs;
    private final Scheduler scheduler;

    public MemberMenu(
            MenuBindings bindings,
            Windows windows,
            PlotRepository plots,
            MembersMenu.Verbs verbs,
            Scheduler scheduler) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.verbs = Objects.requireNonNull(verbs, "verbs");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        Objects.requireNonNull(bindings, "bindings");

        bindings.action(ACTION_GRADE, this::grade);
        bindings.action(ACTION_REMOVE, this::remove);
        bindings.action(ACTION_BAN, this::ban);
        bindings.placeholder(PLACEHOLDER_BUILD, context -> state(context, TrustGrade.BUILD));
        bindings.placeholder(PLACEHOLDER_INTERACT, context -> state(context, TrustGrade.INTERACT));
        bindings.placeholder(PLACEHOLDER_CONTAINER, context -> state(context, TrustGrade.CONTAINER));
        bindings.placeholder(PLACEHOLDER_SETTINGS, context -> state(context, TrustGrade.SETTINGS));
    }

    private void grade(MenuActionContext context) {
        Player viewer = context.viewer();
        Optional<TrustGrade> grade = TrustGrade.parse(context.arg());
        Optional<MembersMenu.Row> subject = subjectOf(context.context());
        MenuControl control = context.control();
        if (grade.isEmpty() || subject.isEmpty()) {
            return;
        }
        MembersMenu.Row row = subject.get();
        scheduler.async(() -> {
            Set<TrustGrade> now = EnumSet.noneOf(TrustGrade.class);
            now.addAll(held(row));
            if (!now.remove(grade.get())) {
                now.add(grade.get());
            }
            verbs.replies().granted(viewer, verbs.grant().run(viewer.getUniqueId(), row.plot(), row.player(), now));
            scheduler.entity(viewer, control::refresh);
        });
    }

    private void remove(MenuActionContext context) {
        Player viewer = context.viewer();
        subjectOf(context.context())
                .ifPresent(row -> scheduler.async(() -> {
                    verbs.replies().revoked(viewer, verbs.revoke().run(viewer.getUniqueId(), row.plot(), row.player()));
                    scheduler.entity(viewer, () -> windows.open(viewer, MembersMenu.MENU, row.plot()));
                }));
    }

    private void ban(MenuActionContext context) {
        Player viewer = context.viewer();
        subjectOf(context.context())
                .ifPresent(row -> scheduler.async(() -> {
                    verbs.replies().banned(viewer, verbs.ban().run(viewer.getUniqueId(), row.plot(), row.player()));
                    scheduler.entity(viewer, () -> windows.open(viewer, MembersMenu.MENU, row.plot()));
                }));
    }

    private String state(MenuContext context, TrustGrade grade) {
        return subjectOf(context)
                .map(row -> held(row).contains(grade) ? ON : OFF)
                .orElse(OFF);
    }

    private Set<TrustGrade> held(MembersMenu.Row row) {
        return plots.find(row.plot())
                .map(plot -> plot.members().getOrDefault(row.player(), Set.of()))
                .orElse(Set.of());
    }

    private static Optional<MembersMenu.Row> subjectOf(MenuContext context) {
        return context.subjectRaw().filter(MembersMenu.Row.class::isInstance).map(MembersMenu.Row.class::cast);
    }
}
