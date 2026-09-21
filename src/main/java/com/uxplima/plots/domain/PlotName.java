package com.uxplima.plots.domain;

import java.util.Objects;

import org.jspecify.annotations.NullMarked;

/**
 * The name an owner writes on their plot, which is what a visitor reads and what the gallery searches.
 *
 * <p>It is plain text and it is never MiniMessage. A player who could write markup into a name could write a
 * colour the server never approved, a hover that says one thing and a click that runs another, and the name
 * is drawn in a window that every other player opens. The plugin colours the name itself, from the theme, so
 * nothing is lost by refusing the markup.
 *
 * <p>The length is the operator's rather than a number here, because a server whose menu is wide can afford
 * a longer name than one whose hologram is narrow.
 */
@NullMarked
public final class PlotName {

    private final String value;

    private PlotName(String value) {
        this.value = value;
    }

    /**
     * Read a name a player typed.
     *
     * @throws IllegalArgumentException when the name is blank, longer than {@code maxLength}, or holds a
     *     character that would let it escape the line it is drawn in
     */
    public static PlotName of(String raw, int maxLength) {
        Objects.requireNonNull(raw, "raw");
        if (maxLength < 1) {
            throw new IllegalArgumentException("a name cannot be limited to " + maxLength + " characters");
        }
        String trimmed = raw.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("a plot name cannot be blank");
        }
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException("a plot name takes " + maxLength + " characters at most");
        }
        for (int index = 0; index < trimmed.length(); index++) {
            char character = trimmed.charAt(index);
            if (Character.isISOControl(character)) {
                throw new IllegalArgumentException("a plot name cannot hold a control character");
            }
            // The two characters MiniMessage reads as a tag. Refused rather than escaped, because an
            // escaped tag still reaches a translator's file and reads as a mistake there.
            if (character == '<' || character == '>') {
                throw new IllegalArgumentException("a plot name cannot hold '<' or '>'");
            }
            // Section is the legacy colour escape. A client renders it even when nothing here does.
            if (character == '§' || character == '&') {
                throw new IllegalArgumentException("a plot name cannot hold a colour code");
            }
        }
        return new PlotName(trimmed);
    }

    /** The name as it is drawn. */
    public String value() {
        return value;
    }

    /** The name folded for a search, so that looking for "castle" finds "Sky Castle". */
    public String searchKey() {
        return value.toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PlotName name && value.equals(name.value);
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
