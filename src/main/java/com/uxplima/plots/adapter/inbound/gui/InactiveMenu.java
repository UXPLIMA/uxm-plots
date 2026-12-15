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

@NullMarked
public final class InactiveMenu {

    public static final String MENU = "inactive";

    public static final int ROWS = 6;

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

    @FunctionalInterface
    public interface Release {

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

    public void open(Player staff) {
        Objects.requireNonNull(staff, "staff");
        windows.open(staff, MENU, null);
    }

    private void visit(MenuActionContext context) {
        Player viewer = context.viewer();
        InactivePlots.Dormant dormant = context.entry(InactivePlots.Dormant.class);
        viewer.closeInventory();
        scheduler.async(() -> travel.goToPlot(viewer, dormant.plot().id()));
    }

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

    public List<InactivePlots.Dormant> marked() {
        return inactive.get().expired();
    }

    private String days(InactivePlots.Dormant dormant) {
        return String.valueOf(Math.max(
                0L, Duration.between(dormant.lastSeen(), clock.instant()).toDays()));
    }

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
