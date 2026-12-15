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

@NullMarked
public final class Guestbook {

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

    @NullMarked
    public sealed interface Outcome {

        record Written(GuestbookNote note) implements Outcome {}

        record Removed(GuestbookNote note) implements Outcome {}

        record Pinned(GuestbookNote note) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotAVisitor(Plot plot) implements Outcome {}

        record TooSoon(Duration left) implements Outcome {}

        record TooLong(int limit) implements Outcome {}

        record NotAllowed(String why) implements Outcome {}

        record HeldBack() implements Outcome {}

        record NotYours(Plot plot) implements Outcome {}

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

    public Outcome sign(UUID author, PlotId id, String written) {
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(written, "written");

        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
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
        if (written.strip().length() > current.maxLength()) {
            return new Outcome.TooLong(current.maxLength());
        }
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
