package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.application.port.FollowRepository;
import com.uxplima.plots.domain.social.Follow;

/** A follow store in a list, so the rules can be proved without a database. */
final class FakeFollowRepository implements FollowRepository {

    private final List<Follow> held = new ArrayList<>();

    @Override
    public List<Follow> followersOf(UUID builder) {
        return held.stream().filter(one -> one.builder().equals(builder)).toList();
    }

    @Override
    public List<Follow> followedBy(UUID follower) {
        return held.stream()
                .filter(one -> one.follower().equals(follower))
                .sorted(Comparator.comparing(Follow::since).reversed())
                .toList();
    }

    @Override
    public Optional<Follow> find(UUID follower, UUID builder) {
        return held.stream()
                .filter(one -> one.follower().equals(follower) && one.builder().equals(builder))
                .findFirst();
    }

    @Override
    public Set<UUID> everybodyFollowed() {
        Set<UUID> builders = new LinkedHashSet<>();
        for (Follow one : held) {
            builders.add(one.builder());
        }
        return builders;
    }

    @Override
    public void save(Follow follow) {
        remove(follow.follower(), follow.builder());
        held.add(follow);
    }

    @Override
    public void remove(UUID follower, UUID builder) {
        held.removeIf(one -> one.follower().equals(follower) && one.builder().equals(builder));
    }

    /** How many follows are held, which one test reads to prove nothing was written twice. */
    int size() {
        return held.size();
    }
}
