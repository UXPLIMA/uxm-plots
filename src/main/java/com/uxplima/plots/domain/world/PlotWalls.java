package com.uxplima.plots.domain.world;

import java.util.Objects;

import org.jspecify.annotations.NullMarked;

/**
 * The raised ring around a plot, and the one block of it that says whether the plot is taken.
 *
 * <p>The top is two materials rather than one because it is the cheapest signal this product has: a player
 * walking the roads sees which plots are free without opening anything, typing anything or reading a
 * hologram. Every product in this market that bothers with it uses a slab, and a slab is what the shipped
 * world writes, but nothing here insists on one.
 *
 * @param body the block the ring is built of, from the ground up to the surface
 * @param unclaimedTop the block on top of the ring while nobody owns the plot
 * @param claimedTop the block on top of the ring once somebody does
 */
@NullMarked
public record PlotWalls(String body, String unclaimedTop, String claimedTop) {

    public PlotWalls {
        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(unclaimedTop, "unclaimedTop");
        Objects.requireNonNull(claimedTop, "claimedTop");
        if (body.isBlank() || unclaimedTop.isBlank() || claimedTop.isBlank()) {
            throw new IllegalArgumentException("a wall names no material");
        }
    }

    /** The block that belongs on top of the ring, given whether the plot is owned. */
    public String topFor(boolean claimed) {
        return claimed ? claimedTop : unclaimedTop;
    }
}
