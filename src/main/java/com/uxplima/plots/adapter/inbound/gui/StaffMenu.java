package com.uxplima.plots.adapter.inbound.gui;

import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.ReportDesk;
import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.report.Report;
import com.uxplima.plots.domain.report.ReportState;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.runtime.MenuControl;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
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
 * <p>A report is chosen with a click and decided with one of three buttons under the list. The buttons stood
 * there from the start and asked for "the report you are looking at", and nothing ever said which that was:
 * each of them threw on a real server, because a button outside the list has no row of its own. Choosing is
 * kept per member of staff, and the buttons name what was chosen, so a decision is never about a report
 * somebody did not mean.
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
    private static final String ACTION_CHOOSE = "plots:report-choose";
    private static final String ACTION_VALID = "plots:report-valid";
    private static final String ACTION_CLEANED = "plots:report-cleaned";
    private static final String ACTION_UNFOUNDED = "plots:report-unfounded";

    private static final String CONDITION_EMPTY = "plots:queue-empty";

    private static final String PLACEHOLDER_PLOT = "report_plot";
    private static final String PLACEHOLDER_TITLE = "report_title";
    private static final String PLACEHOLDER_WHO = "report_who";
    private static final String PLACEHOLDER_REASON = "report_reason";
    private static final String PLACEHOLDER_WHEN = "report_when";
    private static final String PLACEHOLDER_COUNT = "reports_open";
    private static final String PLACEHOLDER_CHOSEN = "report_chosen";

    private final Windows windows;
    private final ReportDesk desk;
    private final PlotTravel travel;
    private final Scheduler scheduler;
    private final Clock clock;
    private final Function<PlotId, String> titles;
    private final Messages messages;
    private final Function<UUID, String> directory;

    /** The report each member of staff last clicked, which the three buttons decide. */
    private final Map<UUID, Report> chosen = new ConcurrentHashMap<>();

    public StaffMenu(
            MenuBindings bindings,
            Windows windows,
            ReportDesk desk,
            PlotTravel travel,
            Scheduler scheduler,
            Function<UUID, String> names,
            Function<PlotId, String> titles,
            Clock clock,
            Messages messages) {
        this.messages = Objects.requireNonNull(messages, "messages");
        this.windows = Objects.requireNonNull(windows, "windows");
        this.desk = Objects.requireNonNull(desk, "desk");
        this.travel = Objects.requireNonNull(travel, "travel");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(bindings, "bindings");
        this.directory = Objects.requireNonNull(names, "names");
        this.titles = Objects.requireNonNull(titles, "titles");

        bindings.list(LIST, context -> desk.open());
        bindings.action(ACTION_VISIT, this::visit);
        bindings.action(ACTION_CHOOSE, this::choose);
        bindings.placeholder(PLACEHOLDER_CHOSEN, context -> chosenLine(context.viewer()));
        bindings.action(ACTION_VALID, context -> decide(context, ReportState.VALID));
        bindings.action(ACTION_CLEANED, context -> decide(context, ReportState.CLEANED));
        bindings.action(ACTION_UNFOUNDED, context -> decide(context, ReportState.UNFOUNDED));
        bindings.condition(CONDITION_EMPTY, (context, arguments) -> desk.open().isEmpty());
        bindings.placeholder(
                PLACEHOLDER_PLOT,
                context -> reportOf(context)
                        .map(report -> report.plot().toString())
                        .orElse(""));
        // What a row is titled with: the plot's name, or its owner's. The id stays a fact under it, for staff who
        // need to know where it is.
        bindings.placeholder(
                PLACEHOLDER_TITLE,
                context -> reportOf(context)
                        .map(report -> titles.apply(report.plot()))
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
                        .map(report -> readable(report, messages.localeOf(context.viewer())))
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

    /** Choose the report that was clicked, for the three buttons to decide. */
    private void choose(MenuActionContext context) {
        Player viewer = context.viewer();
        Report report = context.entry(Report.class);
        chosen.compute(viewer.getUniqueId(), (who, before) -> report);
        context.control().refresh();
    }

    /**
     * Decide the report that was chosen.
     *
     * <p>That one and not the oldest on its plot. A member of staff working through a queue is looking at
     * a row, and two reports about the same plot are two different people to answer. Taken off the chosen
     * list as it is decided, so a second click decides nothing twice.
     */
    private void decide(MenuActionContext context, ReportState decision) {
        Player viewer = context.viewer();
        Report[] taken = new Report[1];
        chosen.computeIfPresent(viewer.getUniqueId(), (who, report) -> {
            taken[0] = report;
            return null;
        });
        Report report = taken[0];
        if (report == null) {
            messages.send(viewer, Keys.ADMIN_REPORT_CHOOSE_FIRST);
            return;
        }
        MenuControl control = context.control();
        scheduler.async(() -> {
            desk.decide(viewer, report, decision);
            scheduler.entity(viewer, control::refresh);
        });
    }

    /** What the three buttons say they will decide, in the reader's words. */
    private String chosenLine(Player viewer) {
        Report report = chosen.get(viewer.getUniqueId());
        if (report == null) {
            return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(messages.render(viewer, Keys.MENU_STAFF_NONE_CHOSEN));
        }
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(messages.render(
                        viewer,
                        Keys.MENU_STAFF_CHOSEN,
                        Text.placeholder("plot", titles.apply(report.plot())),
                        Text.placeholder("who", directory.apply(report.reporter()))));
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
