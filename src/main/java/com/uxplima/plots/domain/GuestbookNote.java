package com.uxplima.plots.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record GuestbookNote(PlotId plot, UUID author, NoteText text, Instant when, boolean pinned) {

    public GuestbookNote {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(when, "when");
    }

    public static GuestbookNote left(PlotId plot, UUID author, NoteText text, Instant when) {
        return new GuestbookNote(plot, author, text, when, false);
    }

    public GuestbookNote pinnedTo(boolean top) {
        return new GuestbookNote(plot, author, text, when, top);
    }

    public boolean is(UUID who, Instant written) {
        return author.equals(who) && when.equals(written);
    }
}
