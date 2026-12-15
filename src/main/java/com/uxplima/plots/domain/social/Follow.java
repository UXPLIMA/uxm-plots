package com.uxplima.plots.domain.social;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Follow(UUID follower, UUID builder, Instant since, boolean muted) {

    public Follow {
        Objects.requireNonNull(follower, "follower");
        Objects.requireNonNull(builder, "builder");
        Objects.requireNonNull(since, "since");
        if (follower.equals(builder)) {
            throw new IllegalArgumentException("nobody follows themselves: they were there when it happened");
        }
    }

    public static Follow started(UUID follower, UUID builder, Instant when) {
        return new Follow(follower, builder, when, false);
    }

    public Follow muted(boolean quiet) {
        return new Follow(follower, builder, since, quiet);
    }

    public boolean wantsTelling() {
        return !muted;
    }
}
