package com.uxplima.plots.adapter.inbound.gui;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.Confirmations;
import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.application.InactivePlots;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * The plots nobody has come back to, which is {@code menus/inactive.conf}.
 *
 * <p>Requirement seventy eight says a plot whose owner has stopped coming is marked rather than taken: it
 * appears on the staff list and the operator decides. Both halves of that were written. The marking is
 * worked out from the clock on every read, and the automatic release is off in the shipped file. <b>The
 * deciding was a chat list.</b> A header, a line per plot, and then nothing: no verb on the list at all,
 * so the operator read a plot's coordinates off the chat and went looking for a command to type them into.
 *
 * <p>Requirement eighty five is what makes that a defect rather than a preference. A member of staff on
 * Bedrock reads that list as a wall of text they cannot act on, and this plugin's contract says a window a
 * Bedrock player cannot use is unfinished. The report queue was moved for exactly this reason and the
 * other half of the same bench was left behind.
 *
 * <p>The list is read every time the window is drawn rather than captured when it opens, so a plot a
 * colleague released leaves the list while somebody is looking at it, and an owner who logged in a minute
 * ago is off it before anybody can act on a name that is no longer true.
 *
 * <p><b>Releasing is asked twice</b>, the way a clear, a reset and an abandon are. Those three put a build
 * back to how the world made it; this hands the square to whoever claims it next, with the ratings, the
 * guestbook and the tips going with it, and the owner it is taken from is by definition not here to be
 * asked. The picture comes first either way, and the release itself is the timer's own path rather than a
 * second copy of it.
 *
 * <p>Two windows draw over the same slot and they say different things. Nothing marked because everybody
 * came back is not the same as nothing marked because this server never marks anything, and an operator
 * who cannot tell those apart concludes the list is broken.
 */
@NullMarked
public final class InactiveMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "inactive";

    /** The rows the window falls back to when its file names none. */
    public static final int ROWS = 6;

    /** The list a file lays the marked plots out in. */
    public static final String LIST = "plots:inactive";

    private static final String ACTION_VISIT = "plots:inactive-visit";
    private static final String ACTION_RELEASE = "plots:inactive-release";

    private static final String CONDITION_EMPTY = "plots:inactive-empty";
    private static final String CONDITION_OFF = "plots:inactive-off";

    private static final String PLACEHOLDER_PLOT = "inactive_plot";
    private static final String PLACEHOLDER_TITLE = "inactive_title";
    private static final String PLACEHOLDER_OWNER = "inactive_owner";
    private static final String PLACEHOLDER_AWAY = "inactive_away";
    private static final String PLACEHOLDER_SINCE = "inactive_since";
    private static final String PLACEHOLDER_COUNT = "inactive_count";

    /**
     * Releasing one marked plot, which is the timer's own path and not a second copy of it.
     *
     * <p>A seam rather than the class itself, because the release is built long after the windows are and
     * the boot hands this over once it exists.
     */
    @FunctionalInterface
    public interface Release {

        /** Give {@code dormant} back, photographing it first, and tell {@code staff} what happened. */
        void byHand(Player staff, InactivePlots.Dormant dormant);
    }

    private final Windows windows;
    private final Supplier<InactivePlots> inactive;
    private final Release release;
    private final Confirmations confirmations;
    private final Messages messages;
    private final PlotTravel travel;
    private final Scheduler scheduler;
    private final Clock clock;

    public InactiveMenu(
            MenuBindings bindings,
            Windows windows,
            Supplier<InactivePlots> inactive,
            Release release,
            Confirmations confirmations,
            Messages messages,
            PlotTravel travel,
            Scheduler scheduler,
            Function<UUID, String> names,
            Function<PlotId, String> titles,
            Clock clock) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.inactive = Objects.requireNonNull(inactive, "inactive");
        this.release = Objects.requireNonNull(release, "release");
        this.confirmations = Objects.requireNonNull(confirmations, "confirmations");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.travel = Objects.requireNonNull(travel, "travel");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(bindings, "bindings");
        Function<UUID, String> directory = Objects.requireNonNull(names, "names");

        bindings.list(LIST, context -> marked());
        bindings.action(ACTION_VISIT, this::visit);
        bindings.action(ACTION_RELEASE, this::give);
        bindings.condition(CONDITION_EMPTY, (context, arguments) -> marked().isEmpty());
        bindings.condition(
                CONDITION_OFF, (context, arguments) -> !this.inactive.get().isOn());
        bindings.placeholder(
                PLACEHOLDER_PLOT,
                context -> dormantOf(context)
                        .map(dormant -> dormant.plot().id().toString())
                        .orElse(""));
        Objects.requireNonNull(titles, "titles");
        bindings.placeholder(
                PLACEHOLDER_TITLE,
                context -> dormantOf(context)
                        .map(dormant -> titles.apply(dormant.plot().id()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_OWNER,
                context -> dormantOf(context)
                        .map(dormant -> directory.apply(dormant.plot().owner()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_AWAY, context -> dormantOf(context).map(this::days).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_SINCE,
                context -> dormantOf(context)
                        .map(dormant -> readable(dormant, messages.localeOf(context.viewer())))
                        .orElse(""));
        bindings.placeholder(PLACEHOLDER_COUNT, context -> String.valueOf(marked().size()));
    }

    /** Show the marked plots to one member of staff. */
    public void open(Player staff) {
        Objects.requireNonNull(staff, "staff");
        windows.open(staff, MENU, null);
    }

    /** Go and look at the build before deciding anything about it. */
    private void visit(MenuActionContext context) {
        Player viewer = context.viewer();
        InactivePlots.Dormant dormant = context.entry(InactivePlots.Dormant.class);
        viewer.closeInventory();
        scheduler.async(() -> travel.goToPlot(viewer, dormant.plot().id()));
    }

    /**
     * Give the plot the cursor is on back, asked twice.
     *
     * <p>The plot rather than the oldest marked one. A member of staff working down a list is looking at a
     * row, and the row above it belongs to somebody else.
     *
     * <p>The window is not closed either way. A first click that asks and then shut the list would be a
     * confirmation nobody can answer, and a second click that released and then shut it would hide whether
     * the plot actually went.
     */
    private void give(MenuActionContext context) {
        Player viewer = context.viewer();
        InactivePlots.Dormant dormant = context.entry(InactivePlots.Dormant.class);
        if (!confirmations.confirmed(
                viewer.getUniqueId(), "release:" + dormant.plot().id())) {
            messages.send(
                    viewer,
                    Keys.ADMIN_INACTIVE_RELEASE_ASK,
                    Text.placeholder("plot", dormant.plot().id().toString()));
            return;
        }
        scheduler.async(() -> release.byHand(viewer, dormant));
    }

    /** Every marked plot, longest away first, read fresh on every draw. */
    public List<InactivePlots.Dormant> marked() {
        return inactive.get().expired();
    }

    /** How long the owner has been away, in whole days, which is the unit a period is written in. */
    private String days(InactivePlots.Dormant dormant) {
        return String.valueOf(Math.max(
                0L, Duration.between(dormant.lastSeen(), clock.instant()).toDays()));
    }

    /** The day they were last seen, in the server's zone and the reader's language, without the time of day. */
    private String readable(InactivePlots.Dormant dormant, Locale reader) {
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(reader)
                .withZone(clock.getZone() == null ? ZoneId.systemDefault() : clock.getZone())
                .format(dormant.lastSeen());
    }

    private static Optional<InactivePlots.Dormant> dormantOf(MenuContext context) {
        return context.entry().filter(InactivePlots.Dormant.class::isInstance).map(InactivePlots.Dormant.class::cast);
    }
}
