package com.uxplima.plots.domain;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * The name an operator gave one way of paying.
 *
 * <p>Nothing in this plugin knows a currency. {@code currencies.conf} is the whole list, and a price
 * anywhere else names one of its ids. A plugin that knew what {@code coins} was would be a plugin that
 * could not be installed on a server whose money is called something else.
 *
 * <p>Lowercase, letters, digits and hyphens, for the reason a tag is: this is a key in a file, a column in
 * a table, a word somebody types and a suggestion offered back, and a key that reads differently in four
 * places is four chances for one of them to miss.
 *
 * @param id the word itself, already lowered and checked
 */
@NullMarked
public record CurrencyId(String id) implements Comparable<CurrencyId> {

    /** The longest an id may be, which is what fits in the column that stores a tip. */
    public static final int MAX_LENGTH = 32;

    public CurrencyId {
        Objects.requireNonNull(id, "id");
        if (!looksLikeAnId(id)) {
            throw new IllegalArgumentException("not a currency id: " + id);
        }
    }

    /** Read what somebody typed or what a file wrote, or nothing when it is not an id. */
    public static Optional<CurrencyId> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String lowered = raw.trim().toLowerCase(Locale.ROOT);
        return looksLikeAnId(lowered) ? Optional.of(new CurrencyId(lowered)) : Optional.empty();
    }

    @Override
    public int compareTo(CurrencyId other) {
        return id.compareTo(other.id);
    }

    @Override
    public String toString() {
        return id;
    }

    private static boolean looksLikeAnId(String candidate) {
        if (candidate.isEmpty() || candidate.length() > MAX_LENGTH) {
            return false;
        }
        for (int index = 0; index < candidate.length(); index++) {
            char character = candidate.charAt(index);
            boolean allowed = (character >= 'a' && character <= 'z')
                    || (character >= '0' && character <= '9')
                    || character == '-';
            if (!allowed) {
                return false;
            }
        }
        return candidate.charAt(0) != '-' && candidate.charAt(candidate.length() - 1) != '-';
    }
}
