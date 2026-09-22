package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestEntry;

/** Contest entries in a list, ordered the way the real one orders them: oldest first. */
final class FakeContestEntryRepository implements ContestEntryRepository {

    private final List<ContestEntry> rows = new ArrayList<>();

    @Override
    public List<ContestEntry> of(String contest) {
        List<ContestEntry> found = new ArrayList<>(
                rows.stream().filter(entry -> entry.contest().equals(contest)).toList());
        found.sort(Comparator.comparing(ContestEntry::enteredAt));
        return List.copyOf(found);
    }

    @Override
    public Optional<ContestEntry> entryOf(String contest, UUID player) {
        return rows.stream()
                .filter(entry -> entry.contest().equals(contest) && entry.isBuiltBy(player))
                .findFirst();
    }

    @Override
    public Optional<ContestEntry> entryOn(PlotId plot) {
        return rows.stream().filter(entry -> entry.plot().equals(plot)).findFirst();
    }

    @Override
    public void save(ContestEntry entry) {
        rows.removeIf(
                other -> other.contest().equals(entry.contest()) && other.plot().equals(entry.plot()));
        rows.add(entry);
    }

    @Override
    public void remove(String contest, PlotId plot) {
        rows.removeIf(entry -> entry.contest().equals(contest) && entry.plot().equals(plot));
    }

    @Override
    public void forget(String contest) {
        rows.removeIf(entry -> entry.contest().equals(contest));
    }
}
