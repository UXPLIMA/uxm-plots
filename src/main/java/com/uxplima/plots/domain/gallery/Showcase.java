package com.uxplima.plots.domain.gallery;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * The two rows of the gallery that are not the ranking.
 *
 * <p><b>They are two and not one, and that is the decision this whole feature turns on.</b> Staff put a
 * build in the pinned row because it is worth looking at. A player puts their build in the sponsored row
 * because they paid for it. Those are different claims about a build and a gallery that told them apart
 * only by a colour would be a gallery selling the first one.
 *
 * <p>Neither row is the ranking, and neither feeds it. A gallery that sells rank is a gallery nobody
 * trusts, and once a visitor suspects the top of the list was bought, every build in it is worth less.
 */
@NullMarked
public enum Showcase {

    /**
     * What the staff chose.
     *
     * <p>In the order they added them, so a row somebody curated reads the way they curated it.
     */
    PINNED,

    /**
     * What somebody paid for.
     *
     * <p>Shuffled on every draw. Everybody who paid the same price gets the same share of the eyes, and
     * nobody can buy the top of it: there is no top.
     */
    SPONSORED;

    /** The id a command and a table write, which is the name lowered. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Read what a row was written as, or nothing when it is neither. */
    public static Optional<Showcase> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (Showcase row : values()) {
            if (row.name().equals(wanted)) {
                return Optional.of(row);
            }
        }
        return Optional.empty();
    }
}
