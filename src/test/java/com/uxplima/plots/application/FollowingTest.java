package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import com.uxplima.plots.domain.social.Follow;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Listening to what somebody builds.
 *
 * <p>The cases below are the ones that decide whether the feature is bearable. Somebody who can follow the
 * whole server gets a notice every few seconds and mutes the lot. Somebody who cannot mute one builder
 * unfollows them instead, and loses the thing they wanted. And a muted follow that still went out would
 * make the mute a lie.
 */
final class FollowingTest {

    private static final int PLENTY = 100;

    private final FakeFollowRepository follows = new FakeFollowRepository();
    private final Following following = new Following(follows, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

    private final UUID watcher = UUID.randomUUID();
    private final UUID builder = UUID.randomUUID();

    @Nested
    @DisplayName("starting")
    final class Starting {

        @Test
        @DisplayName("writes one follow and says so")
        void writes() {
            assertThat(following.start(watcher, builder, PLENTY)).isInstanceOf(Following.Outcome.Started.class);
            assertThat(follows.size()).isEqualTo(1);
        }

        @Test
        @DisplayName("says so again rather than writing a second row")
        void twice() {
            following.start(watcher, builder, PLENTY);

            assertThat(following.start(watcher, builder, PLENTY)).isInstanceOf(Following.Outcome.Already.class);
            assertThat(follows.size()).isEqualTo(1);
        }

        @Test
        @DisplayName("refuses somebody following themselves")
        void themselves() {
            assertThat(following.start(builder, builder, PLENTY)).isInstanceOf(Following.Outcome.Themselves.class);
            assertThat(follows.size()).isZero();
        }

        @Test
        @DisplayName("refuses once the follower is at the operator's cap")
        void capped() {
            following.start(watcher, builder, 1);

            Following.Outcome outcome = following.start(watcher, UUID.randomUUID(), 1);

            assertThat(outcome).isEqualTo(new Following.Outcome.TooMany(1));
            assertThat(follows.size()).isEqualTo(1);
        }

        @Test
        @DisplayName("lets somebody already at the cap say the same thing again")
        void cappedButAlready() {
            following.start(watcher, builder, 1);

            // Already is asked before the cap. Otherwise somebody at the cap who typed the same name twice
            // would be told they follow too many builders, which is true and is not the answer.
            assertThat(following.start(watcher, builder, 1)).isInstanceOf(Following.Outcome.Already.class);
        }
    }

    @Nested
    @DisplayName("stopping")
    final class Stopping {

        @Test
        @DisplayName("forgets the follow")
        void forgets() {
            following.start(watcher, builder, PLENTY);

            assertThat(following.stop(watcher, builder)).isEqualTo(new Following.Outcome.Stopped(builder));
            assertThat(follows.size()).isZero();
        }

        @Test
        @DisplayName("says there was nothing to stop")
        void nothing() {
            assertThat(following.stop(watcher, builder)).isEqualTo(new Following.Outcome.NotFollowing(builder));
        }
    }

    @Nested
    @DisplayName("muting")
    final class Muting {

        @Test
        @DisplayName("keeps the follow and drops the follower off the notice")
        void quiet() {
            following.start(watcher, builder, PLENTY);

            following.mute(watcher, builder, true);

            assertThat(follows.size()).isEqualTo(1);
            assertThat(following.toTellAbout(builder)).isEmpty();
        }

        @Test
        @DisplayName("puts them back on it")
        void loud() {
            following.start(watcher, builder, PLENTY);
            following.mute(watcher, builder, true);

            following.mute(watcher, builder, false);

            assertThat(following.toTellAbout(builder)).containsExactly(watcher);
        }

        @Test
        @DisplayName("quietens one builder and leaves the others")
        void oneOfSeveral() {
            UUID other = UUID.randomUUID();
            following.start(watcher, builder, PLENTY);
            following.start(watcher, other, PLENTY);

            following.mute(watcher, builder, true);

            assertThat(following.toTellAbout(builder)).isEmpty();
            assertThat(following.toTellAbout(other)).containsExactly(watcher);
        }

        @Test
        @DisplayName("says there is nothing to quieten")
        void nothing() {
            assertThat(following.mute(watcher, builder, true)).isEqualTo(new Following.Outcome.NotFollowing(builder));
        }
    }

    @Nested
    @DisplayName("what the watch walks")
    final class Watched {

        @Test
        @DisplayName("is every builder anybody follows, once each")
        void onceEach() {
            UUID second = UUID.randomUUID();
            following.start(watcher, builder, PLENTY);
            following.start(second, builder, PLENTY);

            assertThat(following.everybodyFollowed()).containsExactly(builder);
        }

        @Test
        @DisplayName("holds a builder whose only follower has muted them")
        void mutedStillWatched() {
            following.start(watcher, builder, PLENTY);
            following.mute(watcher, builder, true);

            // A mute is about what a player hears, not about what the plugin looks at. Dropping the builder
            // from the watch would mean that unmuting them announced every level they had reached meanwhile.
            assertThat(following.everybodyFollowed()).containsExactly(builder);
        }

        @Test
        @DisplayName("is empty when nobody follows anybody")
        void empty() {
            assertThat(following.everybodyFollowed()).isEmpty();
        }
    }

    @Test
    @DisplayName("a follow remembers when it started")
    void remembersWhen() {
        following.start(watcher, builder, PLENTY);

        Follow held = following.followedBy(watcher).getFirst();

        assertThat(held.since()).isEqualTo(Instant.EPOCH);
        assertThat(held.wantsTelling()).isTrue();
    }
}
