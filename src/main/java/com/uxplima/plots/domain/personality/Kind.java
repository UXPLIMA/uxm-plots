package com.uxplima.plots.domain.personality;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * The four things an owner can choose about how their plot feels.
 *
 * <p>An enum rather than four commands with four code paths. Every one of them is the same three steps:
 * read a name, check the catalogue holds it and the player may use it, write it on the plot. Four copies of
 * that would be four chances for one of them to forget the permission.
 */
public enum Kind {

    /** A disc or a sound loop, played to the people inside. */
    MUSIC,

    /** Particles drifting about, drawn for the people inside. */
    AMBIENCE,

    /** What hour it is here, sent to the people inside. */
    TIME,

    /** What the sky is doing here, sent to the people inside. */
    WEATHER;

    /** The id a file, a command and a database column write. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Read what a command wrote, or nothing when it names none of them. */
    public static Optional<Kind> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (Kind kind : values()) {
            if (kind.name().equals(wanted)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}
