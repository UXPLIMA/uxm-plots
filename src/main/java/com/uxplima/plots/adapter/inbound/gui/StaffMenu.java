package com.uxplima.plots.adapter.inbound.gui;

import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.ReportDesk;
import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.domain.report.Report;
import com.uxplima.plots.domain.report.ReportState;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

/**
 * The report queue, which is {@code menus/staff.conf}.
 *
 * <p>Requirement eighty asks for a menu that holds the queue: go to the plot, see who reported it and why,
 * and decide. All three existed as chat commands and none of them as a window, which on its own is a
 * preference. <b>Requirement eighty five makes it a defect:</b> every window this plugin ships reaches a
 * Bedrock player as a native form, and a bench that is chat only is a bench no Bedrock member of staff can
 * use at all. Typing a plot's coordinates on a phone is not a workflow.
 *
 * <p>The queue is read every time the window is drawn rather than captured when it opens, so a report
 * decided by somebody else leaves the list while a colleague is looking at it, which is the one thing a
 * shared queue has to do.
 *
 * <p>Deciding goes through the same desk the command uses. Deciding is four things and not one, and a
 * window that wrote its own version of them would be a queue that pays and does not announce.
 *
 * <p>Going to the plot closes the window first, the way the gallery does. Somebody who has chosen a report
 * has finished with the list, and what they read next is a line about arriving.
 */
@NullMarked
public final class StaffMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "staff";

    /** The rows the queue falls back to when its file names none. */
    public static final int ROWS = 6;

    /** The list a file lays the reports out in. */
    public static final String LIST = "plots:reports";

    private static final String ACTION_VISIT = "plots:report-visit";
    private static final String ACTION_VALID = "plots:report-valid";
    private static final String ACTION_CLEANED = "plots:report-cleaned";
    private static final String ACTION_UNFOUNDED = "plots:report-unfounded";

    private static final String CONDITION_EMPTY = "plots:queue-empty";

    private static final String PLACEHOLDER_PLOT = "report_plot";
    private static final String PLACEHOLDER_WHO = "report_who";
    private static final String PLACEHOLDER_REASON = "report_reason";
    private static final String PLACEHOLDER_WHEN = "report_when";
    private static final String PLACEHOLDER_COUNT = "reports_open";

    private final Windows windows;
    private final ReportDesk desk;
    private final PlotTravel travel;
    private final Scheduler scheduler;
    private final Clock clock;

    public StaffMenu(
            MenuBindings bindings,
            Windows windows,
            ReportDesk desk,
            PlotTravel travel,
            Scheduler scheduler,
            Function<UUID, String> names,
            Clock clock) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.desk = Objects.requireNonNull(desk, "desk");
        this.travel = Objects.requireNonNull(travel, "travel");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(bindings, "bindings");
        Function<UUID, String> directory = Objects.requireNonNull(names, "names");

        bindings.list(LIST, context -> desk.open());
        bindings.action(ACTION_VISIT, this::visit);
        bindings.action(ACTION_VALID, context -> decide(context, ReportState.VALID));
        bindings.action(ACTION_CLEANED, context -> decide(context, ReportState.CLEANED));
        bindings.action(ACTION_UNFOUNDED, context -> decide(context, ReportState.UNFOUNDED));
        bindings.condition(CONDITION_EMPTY, (context, arguments) -> desk.open().isEmpty());
        bindings.placeholder(
                PLACEHOLDER_PLOT,
                context -> reportOf(context)
                        .map(report -> report.plot().toString())
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_WHO,
                context -> reportOf(context)
                        .map(report -> directory.apply(report.reporter()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_REASON,
                context ->
                        reportOf(context).map(report -> report.reason().value()).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_WHEN,
                context -> reportOf(context)
                        .map(report -> readable(report, context.viewer().locale()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_COUNT, context -> String.valueOf(desk.open().size()));
    }

    /** Show the queue to one member of staff. */
    public void open(Player staff) {
        Objects.requireNonNull(staff, "staff");
        windows.open(staff, MENU, null);
    }

    /** Go and look at the plot that was reported. */
    private void visit(MenuActionContext context) {
        Player viewer = context.viewer();
        Report report = context.entry(Report.class);
        viewer.closeInventory();
        scheduler.async(() -> travel.goToPlot(viewer, report.plot()));
    }

    /**
     * Decide the report that was clicked.
     *
     * <p>That one and not the oldest on its plot. A member of staff working through a queue is looking at
     * a row, and two reports about the same plot are two different people to answer.
     */
    private void decide(MenuActionContext context, ReportState decision) {
        Player viewer = context.viewer();
        Report report = context.entry(Report.class);
        scheduler.async(() -> desk.decide(viewer, report, decision));
    }

    /** When a report was filed, in the server's zone and the reader's language, without the time of day. */
    private String readable(Report report, Locale reader) {
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(reader)
                .withZone(clock.getZone() == null ? ZoneId.systemDefault() : clock.getZone())
                .format(report.filedAt());
    }

    private static Optional<Report> reportOf(MenuContext context) {
        return context.entry().filter(Report.class::isInstance).map(Report.class::cast);
    }

    /** Every report still waiting, which a test reads and a window draws. */
    public List<Report> waiting() {
        return desk.open();
    }
}
