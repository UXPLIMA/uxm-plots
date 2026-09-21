package com.uxplima.plots.domain;

import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * What one player thought of a build, from one to five.
 *
 * <p>A number with a floor and a ceiling rather than an int, because a rating that could be seven or minus
 * one is a rating that is one command argument away from being nonsense, and an average built out of
 * nonsense is worse than no average at all.
 */
@NullMarked
public record Stars(int value) {

    /** The worst anybody may give. */
    public static final int LOWEST = 1;

    /** The best anybody may give. */
    public static final int HIGHEST = 5;

    public Stars {
        if (value < LOWEST || value > HIGHEST) {
            throw new IllegalArgumentException("a rating is " + LOWEST + " to " + HIGHEST + ", got " + value);
        }
    }

    /** Read a rating a player typed, or empty when it is not one. */
    public static Optional<Stars> parse(int written) {
        return written < LOWEST || written > HIGHEST ? Optional.empty() : Optional.of(new Stars(written));
    }

    @Override
    public String toString() {
        return Integer.toString(value);
    }
}
