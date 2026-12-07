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

/**
 * What lets a window do anything a branch of {@code /plot} does, without a line of Java per button.
 *
 * <p>A button runs the branch itself, as the player, by the name {@code commands.conf} gives it. So a window
 * and the command cannot disagree about what a verb does or who may use it: they are the same verb. A
 * button is drawn only for a player the branch would answer, and only while the branch is switched on.
 *
 * <p>The words a file writes:
 *
 * <ul>
 *   <li>{@code plots:run:<branch> [words]} runs the branch, by the key {@code commands.conf} names it under,
 *       with the words after it. A prompt's {@code %input%} and any token of these windows, such as
 *       {@code %plot_owner%}, may be among them.
 *   <li>{@code plots:window:<menu>} opens another window about the same plot.
 *   <li>{@code plots:answered:<verb>} counts the yes of the window's own yes and no window as the first
 *       answer a branch that asks twice wants, so {@code clear}, {@code reset} and {@code abandon} run at
 *       once rather than asking again in the chat.
 *   <li>{@code plots:can:<branch>} holds when the branch is on and the viewer holds its node.
 *   <li>{@code plots:here} holds when the viewer stands on the plot the window is about.
 * </ul>
 */
@NullMarked
public final class MenuVerbs {

    public static final String ACTION_RUN = "plots:run";
    public static final String ACTION_WINDOW = "plots:window";
    public static final String ACTION_ANSWERED = "plots:answered";
    public static final String CONDITION_CAN = "plots:can";
    public static final String CONDITION_HERE = "plots:here";

    private static final Pattern TOKEN = Pattern.compile("%([a-z0-9_]+)%");

    /** What the command answers to, as the server registered it. */
    public interface Commands {

        /** The line that runs a branch, without its slash, or empty when it is off or unknown. */
        Optional<String> line(String branch);

        /** Whether this player holds what the branch asks for. */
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

    /**
     * Run a branch for the viewer, from a button.
     *
     * <p>A window about a plot runs only while its viewer stands on it, because every branch acts on the plot
     * under its player. The panel opened from the gallery is about a plot the player may be miles from, and a
     * button there that cleared the plot they happened to stand on would be the worst thing a button could do.
     */
    public void run(MenuActionContext context) {
        // What a player typed into a prompt goes into the line as written, less any percent sign: the line is
        // read for tokens next, and a player who typed one should get what they typed, not its value.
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

    /**
     * Run one branch with the words after it, as the viewer of a window, and say whether it was run.
     *
     * <p>Whether the branch then did what it was asked is its own business, and it tells the player itself.
     */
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

    /** Every token of these windows in the line, answered for this window. A token nobody knows stays. */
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

    /** The plot a window is about: its subject, or the plot a picker was opened over. */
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
