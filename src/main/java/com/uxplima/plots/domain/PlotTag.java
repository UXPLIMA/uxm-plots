package com.uxplima.plots.domain;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record PlotTag(String id) implements Comparable<PlotTag> {

    public static final int MAX_LENGTH = 24;

    public PlotTag {
        Objects.requireNonNull(id, "id");
        if (!looksLikeATag(id)) {
            throw new IllegalArgumentException("not a tag id: " + id);
        }
    }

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
        return candidate.charAt(0) != '-' && candidate.charAt(candidate.length() - 1) != '-';
    }
}
