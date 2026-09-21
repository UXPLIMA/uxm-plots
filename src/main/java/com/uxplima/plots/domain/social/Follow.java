package com.uxplima.plots.domain.social;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * One player wanting to hear what another builds.
 *
 * <p>One way round and never both. Following somebody is not a friendship and does not ask their
 * permission: a builder whose work people want to see has no say in who watches, the same way a gallery
 * has no say in who walks past it.
 *
 * <p>Muting is kept on the follow rather than on the follower. Somebody who follows nine builders and is
 * tired of one of them mutes that one, and a mute that covered all nine would make them unfollow instead,
 * which loses the thing they wanted.
 *
 * @param follower who is listening
 * @param builder who they are listening to
 * @param since when they started, which orders a list and settles nothing else
 * @param muted whether they have asked for quiet without letting go
 */
public record Follow(UUID follower, UUID builder, Instant since, boolean muted) {

    public Follow {
        Objects.requireNonNull(follower, "follower");
        Objects.requireNonNull(builder, "builder");
        Objects.requireNonNull(since, "since");
        if (follower.equals(builder)) {
            throw new IllegalArgumentException("nobody follows themselves: they were there when it happened");
        }
    }

    /** A follow the moment it starts, which is never muted: somebody muting at once would not follow. */
    public static Follow started(UUID follower, UUID builder, Instant when) {
        return new Follow(follower, builder, when, false);
    }

    /** The same follow, quiet or loud again. */
    public Follow muted(boolean quiet) {
        return new Follow(follower, builder, since, quiet);
    }

    /** Whether this one should be told about something. */
    public boolean wantsTelling() {
        return !muted;
    }
}
