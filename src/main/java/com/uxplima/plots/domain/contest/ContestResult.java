package com.uxplima.plots.domain.contest;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.Nullable;

public record ContestResult(
        String contest,
        int place,
        PlotId plot,
        Set<UUID> builders,
        @Nullable String teamName,
        double score,
        int votes,
        Instant closedAt) {

    public ContestResult {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(builders, "builders");
        Objects.requireNonNull(closedAt, "closedAt");
        if (place < 1) {
            throw new IllegalArgumentException("a result cannot be place " + place);
        }
        if (builders.isEmpty()) {
            throw new IllegalArgumentException("a result with nobody behind it is not a result");
        }
        builders = Set.copyOf(builders);
    }

    public Optional<String> team() {
        return Optional.ofNullable(teamName);
    }

    public boolean isWinner() {
        return place == 1;
    }

    public static ContestResult of(
            String contest, int place, ContestEntry entry, double score, int votes, Instant when) {
        Objects.requireNonNull(entry, "entry");
        return new ContestResult(
                contest, place, entry.plot(), entry.builders(), entry.team().orElse(null), score, votes, when);
    }

    public List<UUID> paid() {
        return List.copyOf(builders);
    }
}
