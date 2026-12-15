package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.social.Follow;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface FollowRepository {

    List<Follow> followersOf(UUID builder);

    List<Follow> followedBy(UUID follower);

    Optional<Follow> find(UUID follower, UUID builder);

    Set<UUID> everybodyFollowed();

    void save(Follow follow);

    void remove(UUID follower, UUID builder);
}
