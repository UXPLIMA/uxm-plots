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

import com.uxplima.plots.adapter.inbound.command.PlotReplies;
import com.uxplima.plots.application.Guestbook;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.GuestbookNote;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.runtime.MenuControl;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class GuestbookMenu {

    public static final String MENU = "guestbook";

    public static final int ROWS = 6;

    public static final String LIST = "plots:notes";

    private static final String ACTION_PIN = "plots:note-pin";
    private static final String ACTION_REMOVE = "plots:note-remove";
    private static final String ACTION_SIGN = "plots:note-sign";

    private static final String CONDITION_EMPTY = "plots:book-empty";
    private static final String CONDITION_PINNED = "plots:note-pinned";

    private static final String PLACEHOLDER_AUTHOR = "note_author";
    private static final String PLACEHOLDER_WHEN = "note_when";
    private static final String PLACEHOLDER_TEXT = "note_text";
    private static final String PLACEHOLDER_COUNT = "book_notes";

    private final Windows windows;

    private final Guestbook guestbook;
    private final PlotReplies replies;
    private final Messages messages;
    private final Scheduler scheduler;
    private final Clock clock;

    public GuestbookMenu(
            MenuBindings bindings,
            Windows windows,
            Guestbook guestbook,
            PlotReplies replies,
            Messages messages,
            Scheduler scheduler,
            Function<UUID, String> names,
            Clock clock) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.guestbook = Objects.requireNonNull(guestbook, "guestbook");
        this.replies = Objects.requireNonNull(replies, "replies");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(bindings, "bindings");
        Function<UUID, String> directory = Objects.requireNonNull(names, "names");

        bindings.list(LIST, context -> notesOf(context));
        bindings.action(ACTION_PIN, context -> tend(context, true));
        bindings.action(ACTION_REMOVE, context -> tend(context, false));
        bindings.action(ACTION_SIGN, this::sign);
        bindings.condition(
                CONDITION_EMPTY, (context, arguments) -> notesOf(context).isEmpty());
        bindings.condition(
                CONDITION_PINNED,
                (context, arguments) ->
                        noteOf(context).map(GuestbookNote::pinned).orElse(false));
        bindings.placeholder(
                PLACEHOLDER_AUTHOR,
                context -> noteOf(context)
                        .map(note -> directory.apply(note.author()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_WHEN,
                context -> noteOf(context)
                        .map(note -> readable(note, messages.localeOf(context.viewer())))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_TEXT,
                context -> noteOf(context).map(note -> note.text().value()).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_COUNT, context -> String.valueOf(notesOf(context).size()));
    }

    public void open(Player player, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        windows.open(player, MENU, plot);
    }

    private void tend(MenuActionContext context, boolean pin) {
        GuestbookNote note = context.entry(GuestbookNote.class);
        Player viewer = context.viewer();
        MenuControl control = context.control();
        scheduler.async(() -> {
            Guestbook.Outcome outcome = pin
                    ? guestbook.pin(viewer.getUniqueId(), note.plot(), note.author(), note.when())
                    : guestbook.remove(viewer.getUniqueId(), note.plot(), note.author(), note.when());
            replies.note(viewer, outcome);
            scheduler.entity(viewer, control::refresh);
        });
    }

    private void sign(MenuActionContext context) {
        Player viewer = context.viewer();
        viewer.closeInventory();
        messages.send(viewer, Keys.PLOT_NOTE_HOW, Text.placeholder("command", replies.commandLine("sign")));
    }

    private String readable(GuestbookNote note, Locale reader) {
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(reader)
                .withZone(clock.getZone() == null ? ZoneId.systemDefault() : clock.getZone())
                .format(note.when());
    }

    private List<GuestbookNote> notesOf(MenuContext context) {
        return context.subjectRaw()
                .filter(PlotId.class::isInstance)
                .map(PlotId.class::cast)
                .map(guestbook::of)
                .orElseGet(List::of);
    }

    private static Optional<GuestbookNote> noteOf(MenuContext context) {
        return context.entry().filter(GuestbookNote.class::isInstance).map(GuestbookNote.class::cast);
    }
}
