package com.uxplima.plots.adapter.inbound.gui;

import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.Confirmations;
import com.uxplima.plots.adapter.inbound.StaffBench;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * The staff bench as a window, laid out by {@code menus/bench.conf}: what staff may do to the plot they are
 * standing on, whoever owns it.
 *
 * <p>The brief's staff window carries the report queue, the inactive list and the admin bench, and the bench
 * was commands only. A member of staff on Bedrock types a subcommand slowly and a reset by mistake quickly.
 *
 * <p>Every button calls the bench the commands call, so the log line, the refusal and the picture taken before
 * a reset are the same from either door. The two that take something away, reset and delete, are asked twice,
 * which the commands are not: a button is far easier to press by mistake than a word is to type. Handing a
 * plot over and ending a contest phase stay commands, because each needs a name typed.
 */
@NullMarked
public final class BenchMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "bench";

    /** The rows the window falls back to when its file names none. */
    public static final int ROWS = 3;

    private static final String ACTION_RESET = "plots:bench-reset";
    private static final String ACTION_SNAPSHOT = "plots:bench-snapshot";
    private static final String ACTION_DELETE = "plots:bench-delete";
    private static final String ACTION_UNLOCK = "plots:bench-unlock";

    private final Supplier<Optional<StaffBench.Verbs>> bench;
    private final Confirmations confirmations;
    private final Messages messages;

    public BenchMenu(
            MenuBindings bindings,
            Supplier<Optional<StaffBench.Verbs>> bench,
            Confirmations confirmations,
            Messages messages) {
        this.bench = Objects.requireNonNull(bench, "bench");
        this.confirmations = Objects.requireNonNull(confirmations, "confirmations");
        this.messages = Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(bindings, "bindings");

        bindings.action(ACTION_RESET, context -> askedTwice(context, "reset", StaffBench.Verbs::reset));
        bindings.action(ACTION_SNAPSHOT, context -> run(context, StaffBench.Verbs::snapshot));
        bindings.action(ACTION_DELETE, context -> askedTwice(context, "delete", StaffBench.Verbs::delete));
        bindings.action(ACTION_UNLOCK, context -> run(context, StaffBench.Verbs::unlock));
    }

    /** Run a verb on the plot the viewer stands on, when the bench exists. */
    private void run(MenuActionContext context, BiConsumer<StaffBench.Verbs, Player> verb) {
        Player viewer = context.viewer();
        bench.get().ifPresent(verbs -> verb.accept(verbs, viewer));
    }

    /**
     * Run a verb that takes something away, on the second click within the confirmation window.
     *
     * <p>The first click says what the second will do. The key the confirmation is held under names the verb,
     * so a reset click followed by a delete click is two first clicks and not one of each.
     */
    private void askedTwice(MenuActionContext context, String verbName, BiConsumer<StaffBench.Verbs, Player> verb) {
        Player viewer = context.viewer();
        if (!confirmations.confirmed(viewer.getUniqueId(), "bench:" + verbName)) {
            messages.send(viewer, Keys.ADMIN_BENCH_ASK, Text.placeholder("verb", verbName));
            return;
        }
        run(context, verb);
    }
}
