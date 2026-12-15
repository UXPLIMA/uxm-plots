package com.uxplima.plots.domain;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record CurrencyId(String id) implements Comparable<CurrencyId> {

    public static final int MAX_LENGTH = 32;

    public CurrencyId {
        Objects.requireNonNull(id, "id");
        if (!looksLikeAnId(id)) {
            throw new IllegalArgumentException("not a currency id: " + id);
        }
    }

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
