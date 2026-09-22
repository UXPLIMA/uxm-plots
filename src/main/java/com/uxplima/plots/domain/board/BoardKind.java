package com.uxplima.plots.domain.board;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * The lists a server can put on a wall.
 *
 * <p>Five, and each answers a different question about what a build is worth. Rating is what people think
 * of it; trending is what people are thinking of it now, which is the only one a build made this week can
 * win; visits is how many have seen it; tips is what people paid for it; level is all of that added up by
 * the operator's own weights.
 *
 * <p>Contest wins is not here. A contest result is a fact about a moment and a board is a running order, and
 * a plugin that put them on the same wall would be claiming the two are comparable. The hall of fame is
 * where a contest belongs.
 */
public enum BoardKind {

    /** What people think of it, weighted by how many of them said so. */
    RATING,

    /** What people have thought about lately, which decays. */
    TRENDING,

    /** How many different people have been there. */
    VISITS,

    /** What it has been tipped, per currency, which is why it is read one currency at a time. */
    TIPS,

    /** How far it has climbed, by the operator's own weights. */
    LEVEL,

    /**
     * What it has won.
     *
     * <p>A board of its own and not a column of the others, because winning a contest is the one thing on
     * a plot that nobody can do twice by being popular. A build that took first place three years ago is
     * still a build that took first place, which is exactly what the other four boards are built to forget.
     */
    HONOURS;

    /** The id a file, a command and a placeholder write, which is the name lowered. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Read what somebody wrote, or nothing when it names no board. */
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
