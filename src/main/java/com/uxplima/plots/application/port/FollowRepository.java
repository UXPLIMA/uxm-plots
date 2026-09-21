package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.social.Follow;
import org.jspecify.annotations.NullMarked;

/** Who is listening to whom. */
@NullMarked
public interface FollowRepository {

    /** Everybody listening to one builder, which is who a notice goes to. */
    List<Follow> followersOf(UUID builder);

    /** Everybody one player is listening to, newest first, which is what a list command reads. */
    List<Follow> followedBy(UUID follower);

    /** One follow, when it exists. */
    Optional<Follow> find(UUID follower, UUID builder);

    /**
     * Every builder somebody is listening to.
     *
     * <p>This is what bounds the level watch. Walking every plot on the server to see whether one has
     * levelled up would be a sweep the size of the world; walking the plots of the builders somebody
     * actually follows is a sweep the size of the social graph, which is a different thing entirely.
     */
    Set<UUID> everybodyFollowed();

    /** Write a follow, whether it is new or muted. */
    void save(Follow follow);

    /** Stop listening. */
    void remove(UUID follower, UUID builder);
}
