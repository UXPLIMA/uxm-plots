package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.uxplima.plots.application.port.ContestResultRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestResult;

/** Contest results in a map, one list per contest, which is what makes a contest settled or not. */
final class FakeContestResultRepository implements ContestResultRepository {

    private final Map<String, List<ContestResult>> rows = new LinkedHashMap<>();

    /** How many times a whole result was written, so a test can prove a contest settles once. */
    int writes;

    @Override
    public List<ContestResult> of(String contest) {
        return List.copyOf(rows.getOrDefault(contest, List.of()));
    }

    @Override
    public boolean settled(String contest, java.time.Instant since) {
        return of(contest).stream().anyMatch(result -> !result.closedAt().isBefore(since));
    }

    @Override
    public List<ContestResult> placesOf(PlotId plot) {
        return rows.values().stream()
                .flatMap(List::stream)
                .filter(result -> result.plot().equals(plot))
                .toList();
    }

    @Override
    public Optional<ContestResult> honourOf(PlotId plot) {
        return rows.values().stream()
                .flatMap(List::stream)
                .filter(result -> result.plot().equals(plot))
                .min(Comparator.comparingInt(ContestResult::place));
    }

    @Override
    public void save(List<ContestResult> places) {
        if (places.isEmpty()) {
            return;
        }
        writes++;
        rows.put(places.get(0).contest(), new ArrayList<>(places));
    }
}
