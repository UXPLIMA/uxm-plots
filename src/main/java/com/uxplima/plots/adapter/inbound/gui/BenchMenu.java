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

@NullMarked
public final class BenchMenu {

    public static final String MENU = "bench";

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
