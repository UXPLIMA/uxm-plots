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
    WEATHER,

    /**
     * Which of the operator's hologram themes the sign over this plot is drawn in.
     *
     * <p>The odd one of the five and the reason it is here rather than in a record of its own: it is not
     * sent to anybody. The other four are a thing each player standing in the plot is shown, and this one
     * changes the sign everybody outside it reads. What makes it the same kind of thing is who chooses it
     * and where the choice comes from: the owner picks a name out of the operator's catalogue, the same
     * way they pick a disc, and requirement seventy one sells it on the same shelf.
     *
     * <p>The theme itself is in {@code hologram.conf} beside the appearance it overrides, because a theme
     * is six values and a catalogue entry is one name. The entry names the theme.
     */
    HOLOGRAM;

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
