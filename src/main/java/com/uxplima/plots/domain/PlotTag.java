package com.uxplima.plots.domain;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * One word a plot wears so the gallery can find it: {@code medieval}, {@code redstone}, {@code spawn}.
 *
 * <p>The tags a server offers are a file, and this is only the shape of one. Nothing here knows which tags
 * exist, what they are called in a language, what they are drawn with or who may wear them: a tag that the
 * domain knew the name of would be a tag an operator could not add.
 *
 * <p>The id is lowercase, letters, digits and hyphens. That is not a style preference. It is a key in a
 * file, a column in a table, an argument somebody types and a suggestion the command offers back, and a
 * key that reads differently in four places is four chances for one of them to miss.
 *
 * @param id the word itself, already lowered and checked
 */
@NullMarked
public record PlotTag(String id) implements Comparable<PlotTag> {

    /** The longest a tag may be, which is what fits in a lore line beside three others. */
    public static final int MAX_LENGTH = 24;

    public PlotTag {
        Objects.requireNonNull(id, "id");
        if (!looksLikeATag(id)) {
            throw new IllegalArgumentException("not a tag id: " + id);
        }
    }

    /**
     * Read what somebody typed, or nothing when it is not a tag id.
     *
     * <p>Empty rather than thrown, because this reads a command argument and a file key alike, and both of
     * them are somebody being wrong in a way that deserves a sentence rather than a stack trace.
     */
    public static Optional<PlotTag> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String lowered = raw.trim().toLowerCase(Locale.ROOT);
        return looksLikeATag(lowered) ? Optional.of(new PlotTag(lowered)) : Optional.empty();
    }

    @Override
    public int compareTo(PlotTag other) {
        return id.compareTo(other.id);
    }

    @Override
    public String toString() {
        return id;
    }

    private static boolean looksLikeATag(String candidate) {
        if (candidate.isEmpty() || candidate.length() > MAX_LENGTH) {
            return false;
        }
        for (int i = 0; i < candidate.length(); i++) {
            char c = candidate.charAt(i);
            boolean allowed = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-';
            if (!allowed) {
                return false;
            }
        }
        // A leading or trailing hyphen reads as a typo and sorts before everything, so it is not a tag.
        return candidate.charAt(0) != '-' && candidate.charAt(candidate.length() - 1) != '-';
    }
}
