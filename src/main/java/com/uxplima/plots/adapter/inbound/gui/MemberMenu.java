package com.uxplima.plots.adapter.inbound.gui;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import org.bukkit.entity.Player;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.runtime.MenuControl;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

/**
 * One member of a plot: their four grades as switches, and the two ways to part with them, laid out by
 * {@code menus/member.conf}. Opened from {@link MembersMenu}.
 *
 * <p>Requirement eleven's four grades are granted separately. A switch throws one grade and leaves the other
 * three as the plot holds them now, read again at the click rather than off the window, so two quick clicks
 * on two switches do not each write the other one back.
 */
@NullMarked
public final class MemberMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "member";

    /** The rows the window falls back to when its file names none. */
    public static final int ROWS = 3;

    private static final String ACTION_GRADE = "plots:grade";
    private static final String ACTION_REMOVE = "plots:member-remove";
    private static final String ACTION_BAN = "plots:member-ban";
    private static final String ACTION_BACK = "plots:members-back";

    private static final String PLACEHOLDER_NAME = "member_name";

    /** Each grade's switch, on or off, named out so a file's reader can find every one of them. */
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
            Scheduler scheduler,
            Function<UUID, String> names) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.verbs = Objects.requireNonNull(verbs, "verbs");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        Objects.requireNonNull(bindings, "bindings");
        Function<UUID, String> directory = Objects.requireNonNull(names, "names");

        bindings.action(ACTION_GRADE, this::grade);
        bindings.action(ACTION_REMOVE, this::remove);
        bindings.action(ACTION_BAN, this::ban);
        bindings.action(
                ACTION_BACK,
                context -> subjectOf(context.context())
                        .ifPresent(row -> windows.open(context.viewer(), MembersMenu.MENU, row.plot())));
        bindings.placeholder(
                PLACEHOLDER_NAME,
                context -> subjectOf(context)
                        .map(row -> directory.apply(row.player()))
                        .orElse(""));
        bindings.placeholder(PLACEHOLDER_BUILD, context -> state(context, TrustGrade.BUILD));
        bindings.placeholder(PLACEHOLDER_INTERACT, context -> state(context, TrustGrade.INTERACT));
        bindings.placeholder(PLACEHOLDER_CONTAINER, context -> state(context, TrustGrade.CONTAINER));
        bindings.placeholder(PLACEHOLDER_SETTINGS, context -> state(context, TrustGrade.SETTINGS));
    }

    /** Throw one grade of the member this window is about, keeping the other three as they are. */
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

    /** Take the member off the plot, and go back to the list, where they are no longer shown. */
    private void remove(MenuActionContext context) {
        Player viewer = context.viewer();
        subjectOf(context.context())
                .ifPresent(row -> scheduler.async(() -> {
                    verbs.replies().revoked(viewer, verbs.revoke().run(viewer.getUniqueId(), row.plot(), row.player()));
                    scheduler.entity(viewer, () -> windows.open(viewer, MembersMenu.MENU, row.plot()));
                }));
    }

    /** Keep them off the plot, which takes their grades with it, and go back to the list. */
    private void ban(MenuActionContext context) {
        Player viewer = context.viewer();
        subjectOf(context.context())
                .ifPresent(row -> scheduler.async(() -> {
                    verbs.replies().banned(viewer, verbs.ban().run(viewer.getUniqueId(), row.plot(), row.player()));
                    scheduler.entity(viewer, () -> windows.open(viewer, MembersMenu.MENU, row.plot()));
                }));
    }

    /**
     * Whether a switch is on, off the plot as it is now.
     *
     * <p>The subject is the row as it was when the window opened, and a switch drawn off it would show the
     * grade from before the click after every refresh.
     */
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
