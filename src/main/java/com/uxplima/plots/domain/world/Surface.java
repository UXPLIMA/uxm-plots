package com.uxplima.plots.domain.world;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * The three faces of a plot an owner may choose the look of.
 *
 * <p>They are one thing and not three. A floor, a wall and a border are all a list of materials with
 * weights laid over a shape, they all come out of the world's own catalogue, they are all gated the same
 * way, and they are all written by the same plan. Three verbs written separately would be three chances to
 * get the gate wrong, and the one that was wrong would be whichever an operator happened not to sell.
 *
 * <p>What differs is the shape each one covers, and that is the only place this enum is read: the inside of
 * the plot, the ring around it, and the one course on top of the ring.
 *
 * <p>The border is the course a claim repaints to say a plot is taken. An owner's own border stands while
 * they hold the plot and the mark goes back over it when they give it up, which is the right way round: the
 * mark exists for people looking for a free plot, and a plot with an owner is not one.
 */
@NullMarked
public enum Surface {

    /** The ground inside the plot, which is the one an owner changes first. */
    FLOOR,

    /** The ring around the plot, at the height of the ground. */
    WALL,

    /** The one course on top of the ring, which is what somebody walking the road actually sees. */
    BORDER;

    /** The word a file writes and a player types. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * The namespace a bought pattern is written under.
     *
     * <p>One per face rather than one for all three, so a floor called {@code brick} and a wall called
     * {@code brick} are two things an operator can sell separately. They usually are.
     */
    public String kind() {
        return id();
    }

    /** Read what somebody typed, or nothing when it names none of them. */
    public static Optional<Surface> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (Surface surface : values()) {
            if (surface.name().equals(wanted)) {
                return Optional.of(surface);
            }
        }
        return Optional.empty();
    }
}
