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

/**
 * The guestbook of one plot, which is {@code menus/guestbook.conf}.
 *
 * <p>The window is a list of what visitors wrote, newest first with the pinned one above them. The file
 * says how many rows, where the notes sit, what each is drawn with and what a click does; what is left is
 * the book itself and who may tidy it.
 *
 * <p>The book is read every time the window is drawn rather than captured when it opens, so an owner who
 * pins a note sees it move without reopening anything.
 *
 * <p>Writing a note is not a button that writes. A player cannot type while a window is open, so the button
 * closes the window and tells them the command. That is one step rather than a prompt that eats the window
 * and hands it back, and it teaches them the command they will use next time.
 */
@NullMarked
public final class GuestbookMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "guestbook";

    /** The rows the guestbook falls back to when its file names none. */
    public static final int ROWS = 6;

    /** The list a file lays the notes out in. */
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

    /** What a player types to write, which the button that cannot type tells them. */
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
        // Captured rather than held as a field: it is read in one placeholder and nowhere else, and a
        // field nothing else reads is a field the next reader has to go looking for.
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

    /** Show the book of one plot. */
    public void open(Player player, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        windows.open(player, MENU, plot);
    }

    /**
     * Pin a note, or take it out.
     *
     * <p>Both go through the use case rather than being decided here, so a button and the command it
     * mirrors cannot come to two different views of who may tidy a book. The read is on the async lane
     * because the use case reads the storage.
     */
    private void tend(MenuActionContext context, boolean pin) {
        GuestbookNote note = context.entry(GuestbookNote.class);
        Player viewer = context.viewer();
        MenuControl control = context.control();
        scheduler.async(() -> {
            Guestbook.Outcome outcome = pin
                    ? guestbook.pin(viewer.getUniqueId(), note.plot(), note.author(), note.when())
                    : guestbook.remove(viewer.getUniqueId(), note.plot(), note.author(), note.when());
            replies.note(viewer, outcome);
            // Drawn again, which is what reads the book again. Without it a pinned note stayed where it was and a
            // removed one stayed on the page until the window was closed and opened.
            scheduler.entity(viewer, control::refresh);
        });
    }

    /**
     * Close the window and say what to type.
     *
     * <p>A player cannot write in the chat while a window is open, so a button that asked for the words
     * would have to take the window away and give it back. Closing it and naming the command is the same
     * number of steps and teaches them the command.
     */
    private void sign(MenuActionContext context) {
        Player viewer = context.viewer();
        viewer.closeInventory();
        messages.send(viewer, Keys.PLOT_NOTE_HOW, Text.placeholder("command", replies.commandLine("sign")));
    }

    /**
     * What a note was written on, in the server's zone and the reader's language, without the time of day.
     *
     * <p>In the reader's language rather than the server's. A formatter that is given no locale takes the
     * machine's, so a Turkish reader on an English host read "Sep 23" under every note.
     */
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
