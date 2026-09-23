package com.uxplima.plots.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import com.uxplima.plots.application.port.GuestbookRepository;
import com.uxplima.plots.application.port.NoteFilter;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.GuestbookNote;
import com.uxplima.plots.domain.NoteText;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import org.jspecify.annotations.NullMarked;

/**
 * Signing somebody's guestbook, and the owner keeping it.
 *
 * <p>Three verbs in one class because they are one thing with one set of rules: who may write, who may
 * tidy, and how many lines a plot keeps. Three classes would be three copies of the ownership check.
 *
 * <p>Nobody signs their own book. A guestbook is what visitors leave, and an owner writing in it is an
 * owner writing their own reviews. The same goes for the people who build there: they are not visiting.
 *
 * <p>How many lines a plot keeps is a limit and not a warning. A book with no limit is a wall, and the
 * oldest unpinned line makes way for the newest, so a plot that has been popular for a year still shows
 * what somebody said this morning. The pinned one never makes way, which is what pinning is for.
 */
@NullMarked
public final class Guestbook {

    /**
     * What the operator has decided about a book.
     *
     * @param maxLength how long a note may be
     * @param forbidden the words they will not have, which nothing here ships
     * @param cooldown how long before the same visitor may write again on the same plot
     * @param keepPerPlot how many notes a plot holds before the oldest unpinned one makes way
     */
    public record Rules(int maxLength, List<String> forbidden, Duration cooldown, int keepPerPlot) {

        public Rules {
            Objects.requireNonNull(forbidden, "forbidden");
            Objects.requireNonNull(cooldown, "cooldown");
            forbidden = List.copyOf(forbidden);
            if (maxLength < 1) {
                throw new IllegalArgumentException("guestbook.max-length must be at least 1, got " + maxLength);
            }
            if (keepPerPlot < 1) {
                throw new IllegalArgumentException("guestbook.keep-per-plot must be at least 1, got " + keepPerPlot);
            }
        }
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** The note is in the book. */
        record Written(GuestbookNote note) implements Outcome {}

        /** One note is gone. */
        record Removed(GuestbookNote note) implements Outcome {}

        /** One note is at the top, and whichever was there is not. */
        record Pinned(GuestbookNote note) implements Outcome {}

        /** Nobody owns this plot, so there is no book. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** The player asking builds here, so they are not a visitor. */
        record NotAVisitor(Plot plot) implements Outcome {}

        /** They wrote lately, and this is how long is left. */
        record TooSoon(Duration left) implements Outcome {}

        /** More characters than the operator allows, and this is how many they do. */
        record TooLong(int limit) implements Outcome {}

        /**
         * The words themselves are the problem, and {@code why} says which rule.
         *
         * <p>A sentence out of the domain, in English, for a log. A player never reads it: they read a
         * line from their own catalogue, because the reason a note was refused is the operator's rule and
         * not the name the code happens to give it.
         */
        record NotAllowed(String why) implements Outcome {}

        /**
         * The server's own filter would not have it.
         *
         * <p>Its own answer rather than the one above, because the two are refusals by different people.
         * The operator's word list is the operator saying no and the line can say which word; a filter is
         * somebody else's plugin saying no and this plugin does not know why, so the line does not pretend
         * to.
         */
        record HeldBack() implements Outcome {}

        /** The owner may keep the book; this player may not. */
        record NotYours(Plot plot) implements Outcome {}

        /** There is no note by that author at that moment. */
        record NoSuchNote(PlotId id) implements Outcome {}
    }

    private final PlotRepository plots;
    private final GuestbookRepository notes;
    private final Supplier<Rules> rules;
    private final Supplier<NoteFilter> filter;

    private final Clock clock;

    public Guestbook(
            PlotRepository plots,
            GuestbookRepository notes,
            Supplier<Rules> rules,
            Supplier<NoteFilter> filter,
            Clock clock) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.notes = Objects.requireNonNull(notes, "notes");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.filter = Objects.requireNonNull(filter, "filter");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Leave a line on somebody's plot. */
    public Outcome sign(UUID author, PlotId id, String written) {
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(written, "written");

        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        // The build's book, whichever square it was written from: a merged build answers every square with
        // its root, and a book kept by square was one book per square, each with its own wait.
        PlotId book = plot.id();
        if (plot.isOwner(author) || plot.isMember(author)) {
            return new Outcome.NotAVisitor(plot);
        }
        Rules current = rules.get();
        Instant now = clock.instant();
        Optional<Duration> wait = waitLeft(book, author, current, now);
        if (wait.isPresent()) {
            return new Outcome.TooSoon(wait.get());
        }
        // The length is checked here rather than read off the exception, because it is the one refusal a
        // player can do something about and the line they read has to carry the number. Every other
        // refusal is one sentence: what you wrote is not something you may write.
        if (written.strip().length() > current.maxLength()) {
            return new Outcome.TooLong(current.maxLength());
        }
        // Asked before the operator's own list and before anything is written. Whatever it hands back is
        // what is kept: checking the typed line and then storing it is a filter that cleans nothing, and
        // it is the shape this goes wrong in, because both lines are right there and either compiles.
        Optional<String> allowed = filter.get().passed(written);
        if (allowed.isEmpty()) {
            return new Outcome.HeldBack();
        }
        NoteText text;
        try {
            text = NoteText.of(allowed.get(), current.maxLength(), current.forbidden());
        } catch (IllegalArgumentException refused) {
            return new Outcome.NotAllowed(Objects.requireNonNullElse(refused.getMessage(), ""));
        }
        GuestbookNote note = GuestbookNote.left(book, author, text, now);
        notes.save(note);
        makeRoom(book, current.keepPerPlot());
        return new Outcome.Written(note);
    }

    /** Take a line out, which the owner does and so does whoever wrote it. */
    public Outcome remove(UUID actor, PlotId id, UUID author, Instant when) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(when, "when");

        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        PlotId book = plot.id();
        // Whoever wrote it may take it back. An owner may take anything out of their own book, and a
        // visitor who regrets a line should not have to ask the person they wrote it about.
        if (!actor.equals(author) && !plot.may(actor, TrustGrade.SETTINGS)) {
            return new Outcome.NotYours(plot);
        }
        Optional<GuestbookNote> found = noteAt(book, author, when);
        if (found.isEmpty()) {
            return new Outcome.NoSuchNote(id);
        }
        notes.remove(book, author, when);
        return new Outcome.Removed(found.get());
    }

    /** Put one line at the top, and whichever was there comes down. */
    public Outcome pin(UUID actor, PlotId id, UUID author, Instant when) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(when, "when");

        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        PlotId book = plot.id();
        if (!plot.may(actor, TrustGrade.SETTINGS)) {
            return new Outcome.NotYours(plot);
        }
        Optional<GuestbookNote> found = noteAt(book, author, when);
        if (found.isEmpty()) {
            return new Outcome.NoSuchNote(id);
        }
        for (GuestbookNote other : notes.of(book)) {
            if (other.pinned() && !other.is(author, when)) {
                notes.save(other.pinnedTo(false));
            }
        }
        GuestbookNote pinned = found.get().pinnedTo(true);
        notes.save(pinned);
        return new Outcome.Pinned(pinned);
    }

    /** Every line on a plot, as the window draws them. */
    public List<GuestbookNote> of(PlotId id) {
        Objects.requireNonNull(id, "id");
        return notes.of(plots.find(id).map(Plot::id).orElse(id));
    }

    private Optional<GuestbookNote> noteAt(PlotId id, UUID author, Instant when) {
        return notes.of(id).stream().filter(note -> note.is(author, when)).findFirst();
    }

    private Optional<Duration> waitLeft(PlotId id, UUID author, Rules current, Instant now) {
        if (current.cooldown().isZero() || current.cooldown().isNegative()) {
            return Optional.empty();
        }
        return notes.lastWrote(id, author)
                .map(last -> current.cooldown().minus(Duration.between(last, now)))
                .filter(left -> !left.isNegative() && !left.isZero());
    }

    /**
     * Drop the oldest unpinned lines until the book fits.
     *
     * <p>A loop rather than one removal, because the limit is a setting an operator lowers on a live server
     * and the books that are already over it have to come down to it the next time somebody writes.
     */
    private void makeRoom(PlotId id, int keep) {
        List<GuestbookNote> held = notes.of(id);
        int over = held.size() - keep;
        for (int index = held.size() - 1; index >= 0 && over > 0; index--) {
            GuestbookNote oldest = held.get(index);
            if (!oldest.pinned()) {
                notes.remove(id, oldest.author(), oldest.when());
                over--;
            }
        }
    }
}
