package com.uxplima.plots.application;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.application.port.FollowRepository;
import com.uxplima.plots.domain.social.Follow;
import org.jspecify.annotations.NullMarked;

/**
 * Listening to what somebody builds.
 *
 * <p>One way round and no permission asked. A builder whose work people want to see has no say in who
 * watches, the same way a gallery has no say in who walks past it, and a follow that had to be accepted
 * would be a friend list with a different name.
 *
 * <p>Nobody follows themselves. They were there when it happened.
 */
@NullMarked
public final class Following {

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** They are listening now. */
        record Started(Follow follow) implements Outcome {}

        /** They have stopped. */
        record Stopped(UUID builder) implements Outcome {}

        /** They have asked for quiet, or for noise again, without letting go. */
        record Muted(Follow follow) implements Outcome {}

        /** They were already listening. */
        record Already(Follow follow) implements Outcome {}

        /** They were not listening, so there is nothing to stop or to quieten. */
        record NotFollowing(UUID builder) implements Outcome {}

        /** Somebody tried to follow themselves. */
        record Themselves() implements Outcome {}

        /** They are listening to as many builders as the operator allows. */
        record TooMany(int most) implements Outcome {}
    }

    private final FollowRepository follows;
    private final Clock clock;

    public Following(FollowRepository follows, Clock clock) {
        this.follows = Objects.requireNonNull(follows, "follows");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Start listening to a builder.
     *
     * @param most how many builders one player may follow. A notice goes to a player rather than to a
     *     list, and somebody following everybody is somebody who will mute the lot, so the cap is what
     *     keeps the notice worth reading.
     */
    public Outcome start(UUID follower, UUID builder, int most) {
        Objects.requireNonNull(follower, "follower");
        Objects.requireNonNull(builder, "builder");
        if (follower.equals(builder)) {
            return new Outcome.Themselves();
        }
        Optional<Follow> already = follows.find(follower, builder);
        if (already.isPresent()) {
            return new Outcome.Already(already.get());
        }
        if (follows.followedBy(follower).size() >= most) {
            return new Outcome.TooMany(most);
        }
        Follow started = Follow.started(follower, builder, clock.instant());
        follows.save(started);
        return new Outcome.Started(started);
    }

    /** Stop listening. */
    public Outcome stop(UUID follower, UUID builder) {
        Objects.requireNonNull(follower, "follower");
        Objects.requireNonNull(builder, "builder");
        if (follows.find(follower, builder).isEmpty()) {
            return new Outcome.NotFollowing(builder);
        }
        follows.remove(follower, builder);
        return new Outcome.Stopped(builder);
    }

    /**
     * Ask for quiet from one builder, or for noise again.
     *
     * <p>Kept on the follow rather than on the follower. Somebody who follows nine builders and is tired of
     * one of them mutes that one; a mute that covered all nine would make them unfollow instead, which
     * loses the thing they wanted.
     */
    public Outcome mute(UUID follower, UUID builder, boolean quiet) {
        Objects.requireNonNull(follower, "follower");
        Objects.requireNonNull(builder, "builder");
        Optional<Follow> held = follows.find(follower, builder);
        if (held.isEmpty()) {
            return new Outcome.NotFollowing(builder);
        }
        Follow changed = held.get().muted(quiet);
        follows.save(changed);
        return new Outcome.Muted(changed);
    }

    /** Everybody who should be told about something one builder did. */
    public List<UUID> toTellAbout(UUID builder) {
        Objects.requireNonNull(builder, "builder");
        return follows.followersOf(builder).stream()
                .filter(Follow::wantsTelling)
                .map(Follow::follower)
                .toList();
    }

    /** Everybody one player is listening to. */
    public List<Follow> followedBy(UUID follower) {
        Objects.requireNonNull(follower, "follower");
        return follows.followedBy(follower);
    }

    /**
     * Every builder anybody is listening to.
     *
     * <p>This is what the level watch walks, and walking it rather than the world is the whole reason the
     * watch is affordable: a server with fifty thousand plots and forty followed builders looks at forty
     * builders' plots.
     */
    public Set<UUID> everybodyFollowed() {
        return follows.everybodyFollowed();
    }
}
