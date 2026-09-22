package com.uxplima.plots.domain.safety;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * The ways an item can take a server down rather than grief a build.
 *
 * <p>Every one of these is a real thing people hand each other on creative servers, and none of them is
 * about somebody being unpleasant: they are items that a client or a server cannot survive rendering.
 * Nobody on a plot needs any of them, which is why they can be refused outright rather than judged.
 *
 * <p>Each one switches off on its own. A server that wants none of this turns them all off, and a server
 * that has one client mod that legitimately makes huge books turns that one off and keeps the rest.
 */
public enum ItemRule {

    /**
     * A book with more text in it than a client can draw.
     *
     * <p>The oldest one in the market and still the most common. A written book with a few hundred
     * kilobytes of pages in it disconnects everybody who opens it and, on some versions, everybody near
     * whoever is holding it.
     */
    CRASH_BOOK,

    /**
     * A firework with a hundred explosions on it.
     *
     * <p>Each explosion is drawn, and the drawing is on the client. A dozen is a nice firework; a hundred
     * is a room full of people whose game stops.
     */
    BROKEN_FIREWORK,

    /**
     * A stack holding more than the item is allowed to hold.
     *
     * <p>Harmless to look at and the reason a duplication bug is worth having: everything downstream
     * assumes the maximum, and a stack of two hundred is how somebody turns one of something into two.
     */
    ILLEGAL_STACK,

    /**
     * An item that never wears out.
     *
     * <p>Not a crash, and it is here anyway: an unbreakable tool on a creative server is somebody handing
     * out a thing the server's own economy was priced without.
     */
    UNBREAKABLE,

    /**
     * A potion with effects nobody can survive, or with more of them than a potion has.
     *
     * <p>An effect at level two hundred and fifty is instant death for whoever it reaches, and a potion
     * with forty effects on it is the client drawing forty icons.
     */
    SUSPICIOUS_POTION,

    /**
     * An attribute modifier far outside what the game hands out.
     *
     * <p>Armour of a thousand, or a knockback resistance that makes somebody a wall. It is the quiet one:
     * nothing looks wrong until somebody cannot be moved.
     */
    OVERPOWERED_ATTRIBUTE,

    /**
     * A player head carrying a texture the server has to fetch.
     *
     * <p>A chest of these makes the server ask a web service once per head, and the asking is on whatever
     * thread opened the chest.
     */
    CUSTOM_SKULL;

    /** The id a file writes, which is the name lowered with hyphens. */
    public String id() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** Read what a file wrote, or nothing when it names none of them. */
    public static Optional<ItemRule> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        for (ItemRule rule : values()) {
            if (rule.name().equals(wanted)) {
                return Optional.of(rule);
            }
        }
        return Optional.empty();
    }
}
