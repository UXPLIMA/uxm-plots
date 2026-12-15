package com.uxplima.plots.domain.contest;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record ArchivedBuild(
        String contest,
        String contestName,
        int place,
        PlotId plot,
        Set<UUID> builders,
        @Nullable String teamName,
        double score,
        Instant archivedAt,
        String file) {

    public ArchivedBuild {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(contestName, "contestName");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(builders, "builders");
        Objects.requireNonNull(archivedAt, "archivedAt");
        Objects.requireNonNull(file, "file");
        if (place < 1) {
            throw new IllegalArgumentException("a build cannot be archived at place " + place);
        }
        if (builders.isEmpty()) {
            throw new IllegalArgumentException("a build with nobody behind it is not worth keeping");
        }
        if (file.isBlank()) {
            throw new IllegalArgumentException("an archived build with no file behind it is a row about nothing");
        }
        builders = Set.copyOf(new LinkedHashSet<>(builders));
    }

    public String namedBy(java.util.function.Function<UUID, String> names) {
        Objects.requireNonNull(names, "names");
        if (teamName != null && !teamName.isBlank()) {
            return teamName;
        }
        return builders.stream().map(names).sorted().findFirst().orElseThrow();
    }
}
