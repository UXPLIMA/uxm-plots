package com.uxplima.plots.domain.world;

import java.util.Objects;

import org.jspecify.annotations.NullMarked;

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

    public String topFor(boolean claimed) {
        return claimed ? claimedTop : unclaimedTop;
    }
}
