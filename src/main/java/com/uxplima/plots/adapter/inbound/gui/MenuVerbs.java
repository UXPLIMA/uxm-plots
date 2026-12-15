package com.uxplima.plots.adapter.inbound.gui;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.Confirmations;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.binding.PlaceholderRegistry;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class MenuVerbs {

    public static final String ACTION_RUN = "plots:run";
    public static final String ACTION_WINDOW = "plots:window";
    public static final String ACTION_ANSWERED = "plots:answered";
    public static final String CONDITION_CAN = "plots:can";
    public static final String CONDITION_HERE = "plots:here";

    private static final Pattern TOKEN = Pattern.compile("%([a-z0-9_]+)%");

    public interface Commands {

        Optional<String> line(String branch);

        boolean may(Player player, String branch);
    }

    private final Windows windows;
    private final PlotLocations where;
    private final Commands commands;
    private final Messages messages;
    private final PlaceholderRegistry placeholders;

    public MenuVerbs(
            MenuBindings bindings,
            Windows windows,
            PlotLocations where,
            Commands commands,
            Confirmations confirmations,
            Messages messages) {
        Objects.requireNonNull(confirmations, "confirmations");
        Objects.requireNonNull(bindings, "bindings");
        this.windows = Objects.requireNonNull(windows, "windows");
        this.where = Objects.requireNonNull(where, "where");
        this.commands = Objects.requireNonNull(commands, "commands");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.placeholders = bindings.placeholders();

        bindings.action(ACTION_RUN, this::run);
        bindings.action(
                ACTION_WINDOW,
                context -> this.windows.open(
                        context.viewer(),
                        context.arg().strip(),
                        context.context().subjectRaw().orElse(null)));
        bindings.action(
                ACTION_ANSWERED,
                context -> plotOf(context.context())
                        .ifPresent(plot -> confirmations.answered(
                                context.viewer().getUniqueId(), context.arg().strip() + ":" + plot)));
        bindings.condition(CONDITION_CAN, (context, arguments) -> can(context.viewer(), arguments));
        bindings.condition(CONDITION_HERE, (context, arguments) -> standsOn(context));
    }

    public void run(MenuActionContext context) {
        String written = context.args(typed -> typed.replace("%", ""))
                .getOrDefault("value", "")
                .strip();
        int space = written.indexOf(' ');
        String branch = space < 0 ? written : written.substring(0, space);
        String rest = space < 0 ? "" : written.substring(space + 1).strip();
        if (!run(context.viewer(), context.context(), branch, rest)) {
            context.refuse();
        }
    }

    public boolean run(Player viewer, MenuContext context, String branch, String rest) {
        Optional<PlotId> about = plotOf(context);
        if (about.isPresent() && !standsOn(viewer, about.get())) {
            messages.send(
                    viewer,
                    Keys.MENU_GO_THERE_FIRST,
                    Text.placeholder("plot", about.get().toString()));
            return false;
        }
        Optional<String> line = commands.line(branch);
        if (line.isEmpty()) {
            return false;
        }
        String filled = fill(rest, context);
        return viewer.performCommand(filled.isEmpty() ? line.get() : line.get() + " " + filled);
    }

    private boolean can(Player viewer, Map<String, String> arguments) {
        String branch = arguments.getOrDefault("value", "").strip();
        return commands.line(branch).isPresent() && commands.may(viewer, branch);
    }

    private boolean standsOn(MenuContext context) {
        return plotOf(context).map(plot -> standsOn(context.viewer(), plot)).orElse(false);
    }

    private boolean standsOn(Player viewer, PlotId plot) {
        @Nullable Location standing = viewer.getLocation();
        if (standing == null) {
            return false;
        }
        return where.at(standing) instanceof PlotLocations.Where.InAPlot inside
                && inside.plot().equals(plot);
    }

    private String fill(String line, MenuContext context) {
        Matcher token = TOKEN.matcher(line);
        StringBuilder filled = new StringBuilder();
        while (token.find()) {
            String name = token.group(1);
            String value =
                    placeholders.has(name) ? placeholders.resolve(name, context).orElse(token.group()) : token.group();
            token.appendReplacement(filled, Matcher.quoteReplacement(value));
        }
        token.appendTail(filled);
        return filled.toString();
    }

    static Optional<PlotId> plotOf(MenuContext context) {
        Object subject = context.subjectRaw().orElse(null);
        if (subject instanceof PlotId id) {
            return Optional.of(id);
        }
        if (subject instanceof ChoicesMenu.Choosing choosing) {
            return Optional.of(choosing.plot());
        }
        return Optional.empty();
    }
}
