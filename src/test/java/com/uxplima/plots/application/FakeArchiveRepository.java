package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.uxplima.plots.application.port.ArchiveRepository;
import com.uxplima.plots.domain.contest.ArchivedBuild;

/** An archive in a list, with no way to take anything out, the way the real one has none. */
final class FakeArchiveRepository implements ArchiveRepository {

    private final List<ArchivedBuild> held = new ArrayList<>();

    @Override
    public List<ArchivedBuild> all() {
        return List.copyOf(held);
    }

    @Override
    public List<ArchivedBuild> of(String contest) {
        return held.stream().filter(build -> build.contest().equals(contest)).toList();
    }

    @Override
    public Optional<ArchivedBuild> at(String contest, int place) {
        return of(contest).stream().filter(build -> build.place() == place).findFirst();
    }

    @Override
    public void keep(ArchivedBuild build) {
        if (at(build.contest(), build.place()).isPresent()) {
            return;
        }
        held.add(build);
    }
}
