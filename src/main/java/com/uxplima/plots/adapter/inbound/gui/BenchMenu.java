package com.uxplima.plots.adapter.inbound.gui;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.Confirmations;
import com.uxplima.plots.adapter.inbound.StaffBench;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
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
    private static final String ACTION_REDSTONE = "plots:bench-redstone";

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

        bindings.action(ACTION_RESET, context -> press(context.viewer(), Verb.RESET));
        bindings.action(ACTION_SNAPSHOT, context -> press(context.viewer(), Verb.SNAPSHOT));
        bindings.action(ACTION_DELETE, context -> press(context.viewer(), Verb.DELETE));
        bindings.action(ACTION_UNLOCK, context -> press(context.viewer(), Verb.UNLOCK));
        bindings.action(ACTION_REDSTONE, context -> press(context.viewer(), Verb.REDSTONE));
    }

    /**
     * One button of the bench: the verb it runs, and the question asked first when it is asked twice.
     *
     * <p>The word is the key a confirmation is held under and never text a player reads. The question is a
     * sentence of its own in every language, because a verb dropped into one sentence went in as English.
     */
    enum Verb {
        RESET("reset", Keys.ADMIN_BENCH_ASK_RESET),
        SNAPSHOT("snapshot", null),
        DELETE("delete", Keys.ADMIN_BENCH_ASK_DELETE),
        UNLOCK("unlock", null),
        REDSTONE("redstone", null);

        private final String word;
        private final @org.jspecify.annotations.Nullable Keys asked;

        Verb(String word, @org.jspecify.annotations.Nullable Keys asked) {
            this.word = word;
            this.asked = asked;
        }
    }

    /**
     * Press one button: run its verb, or for one that takes something away, run it on the second press.
     *
     * <p>The first press of reset or delete says what the second will do. The key the confirmation is held
     * under names the verb, so a reset press followed by a delete press is two first presses and not one of
     * each: nobody resets a plot because they pressed delete a moment ago.
     */
    void press(Player viewer, Verb verb) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(verb, "verb");
        Keys question = verb.asked;
        if (question != null && !confirmations.confirmed(viewer.getUniqueId(), "bench:" + verb.word)) {
            messages.send(viewer, question);
            return;
        }
        bench.get().ifPresent(verbs -> {
            switch (verb) {
                case RESET -> verbs.reset(viewer);
                case SNAPSHOT -> verbs.snapshot(viewer);
                case DELETE -> verbs.delete(viewer);
                case UNLOCK -> verbs.unlock(viewer);
                case REDSTONE -> verbs.redstone(viewer);
            }
        });
    }
}
