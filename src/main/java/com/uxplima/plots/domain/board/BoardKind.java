package com.uxplima.plots.domain.board;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public enum BoardKind {
    RATING,

    TRENDING,

    VISITS,

    TIPS,

    LEVEL,

    HONOURS;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<BoardKind> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (BoardKind kind : values()) {
            if (kind.name().equals(wanted)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}
