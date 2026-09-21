package com.uxplima.plots.domain;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

/**
 * What a visitor writes in a guestbook.
 *
 * <p>Plain text, never MiniMessage, for the same reason a plot name is: this is written by one player and
 * read by every other one in a window, and a player who could write markup could write a colour the server
 * never approved, a hover that says one thing and a click that runs another. The plugin colours it from the
 * theme, so nothing is lost by refusing the markup.
 *
 * <p>The length and the forbidden words are the operator's. A server with a young audience wants a longer
 * list than one without, and a note that fits a hologram on one server does not on another. Nothing here
 * ships a list: a plugin that decided which words a server disallows would be a plugin imposing a culture
 * on people who did not ask for one.
 *
 * <p>The word check is a plain contains over a folded copy, deliberately. A clever matcher that catches
 * every spelling also catches half the words that merely contain one, and an operator who cannot predict
 * what their filter refuses stops using it. What they write is what is refused.
 */
@NullMarked
public final class NoteText {

    private final String value;

    private NoteText(String value) {
        this.value = value;
    }

    /**
     * Read a note somebody typed.
     *
     * @param forbidden the words the operator will not have, already lowercase
     * @throws IllegalArgumentException when the note is blank, too long, holds a character that would let
     *     it escape the line it is drawn in, or holds one of {@code forbidden}
     */
    public static NoteText of(String raw, int maxLength, List<String> forbidden) {
        Objects.requireNonNull(raw, "raw");
        Objects.requireNonNull(forbidden, "forbidden");
        if (maxLength < 1) {
            throw new IllegalArgumentException("a note cannot be limited to " + maxLength + " characters");
        }
        String trimmed = raw.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("a note cannot be blank");
        }
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException("a note takes " + maxLength + " characters at most");
        }
        for (int index = 0; index < trimmed.length(); index++) {
            char character = trimmed.charAt(index);
            if (Character.isISOControl(character)) {
                throw new IllegalArgumentException("a note cannot hold a control character");
            }
            if (character == '<' || character == '>') {
                throw new IllegalArgumentException("a note cannot hold '<' or '>'");
            }
            if (character == '§' || character == '&') {
                throw new IllegalArgumentException("a note cannot hold a colour code");
            }
        }
        String folded = trimmed.toLowerCase(Locale.ROOT);
        for (String word : forbidden) {
            if (!word.isBlank() && folded.contains(word.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("a note cannot hold the word " + word);
            }
        }
        return new NoteText(trimmed);
    }

    /** The note as it is drawn. */
    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof NoteText note && value.equals(note.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value;
    }
}
