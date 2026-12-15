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

@NullMarked
public final class Following {

    @NullMarked
    public sealed interface Outcome {

        record Started(Follow follow) implements Outcome {}

        record Stopped(UUID builder) implements Outcome {}

        record Muted(Follow follow) implements Outcome {}

        record Already(Follow follow) implements Outcome {}

        record NotFollowing(UUID builder) implements Outcome {}

        record Themselves() implements Outcome {}

        record TooMany(int most) implements Outcome {}
    }

    private final FollowRepository follows;
    private final Clock clock;

    public Following(FollowRepository follows, Clock clock) {
        this.follows = Objects.requireNonNull(follows, "follows");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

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

    public Outcome stop(UUID follower, UUID builder) {
        Objects.requireNonNull(follower, "follower");
        Objects.requireNonNull(builder, "builder");
        if (follows.find(follower, builder).isEmpty()) {
            return new Outcome.NotFollowing(builder);
        }
        follows.remove(follower, builder);
        return new Outcome.Stopped(builder);
    }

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

    public List<UUID> toTellAbout(UUID builder) {
        Objects.requireNonNull(builder, "builder");
        return follows.followersOf(builder).stream()
                .filter(Follow::wantsTelling)
                .map(Follow::follower)
                .toList();
    }

    public List<Follow> followedBy(UUID follower) {
        Objects.requireNonNull(follower, "follower");
        return follows.followedBy(follower);
    }

    public Set<UUID> everybodyFollowed() {
        return follows.everybodyFollowed();
    }
}
