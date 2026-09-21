package com.uxplima.plots.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.NullMarked;

/**
 * One line somebody left on somebody else's plot.
 *
 * <p>Several per player per plot, unlike a rating. A rating is an opinion and a second one replaces the
 * first; a note is a visit, and somebody who comes back a month later has something else to say. What
 * stops it being a wall of one person is the cooldown, which is the operator's.
 *
 * <p>The id is the plot, the author and the moment together rather than a generated number. A note is
 * identified by when it was written, which is what a player means when they say "delete the one from
 * yesterday", and a number would be a second thing to store and to show them.
 *
 * @param plot which plot it was left on
 * @param author who wrote it
 * @param text what they wrote
 * @param when they wrote it
 * @param pinned whether the owner has put it at the top
 */
@NullMarked
public record GuestbookNote(PlotId plot, UUID author, NoteText text, Instant when, boolean pinned) {

    public GuestbookNote {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(when, "when");
    }

    /** A note the moment it is written, which is never pinned: pinning is the owner's answer to it. */
    public static GuestbookNote left(PlotId plot, UUID author, NoteText text, Instant when) {
        return new GuestbookNote(plot, author, text, when, false);
    }

    /**
     * The same note at the top of the book, or back among the others.
     *
     * <p>One pinned note per plot is the rule, and it is not held here: a note cannot see its neighbours.
     * Whoever keeps the book unpins the last one.
     */
    public GuestbookNote pinnedTo(boolean top) {
        return new GuestbookNote(plot, author, text, when, top);
    }

    /** Whether this is the note somebody named, which is the plot, the author and the moment together. */
    public boolean is(UUID who, Instant written) {
        return author.equals(who) && when.equals(written);
    }
}
