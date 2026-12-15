package com.uxplima.plots.domain;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class NoteText {

    private final String value;

    private NoteText(String value) {
        this.value = value;
    }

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
