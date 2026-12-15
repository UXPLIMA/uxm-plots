package com.uxplima.plots.domain;

import java.util.Optional;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record Stars(int value) {

    public static final int LOWEST = 1;

    public static final int HIGHEST = 5;

    public Stars {
        if (value < LOWEST || value > HIGHEST) {
            throw new IllegalArgumentException("a rating is " + LOWEST + " to " + HIGHEST + ", got " + value);
        }
    }

    public static Optional<Stars> parse(int written) {
        return written < LOWEST || written > HIGHEST ? Optional.empty() : Optional.of(new Stars(written));
    }

    @Override
    public String toString() {
        return Integer.toString(value);
    }
}
