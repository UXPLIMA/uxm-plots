package com.uxplima.plots.domain.contest;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.Nullable;

public record ContestEntry(
        String contest,
        PlotId plot,
        Set<UUID> builders,
        @Nullable String teamName,
        @Nullable UUID entrant,
        Instant enteredAt) {

    public static final int MAX_TEAM_NAME = 32;

    public ContestEntry {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(builders, "builders");
        Objects.requireNonNull(enteredAt, "enteredAt");
        if (builders.isEmpty()) {
            throw new IllegalArgumentException("an entry with nobody behind it is not an entry");
        }
        if (teamName != null && (teamName.isBlank() || teamName.length() > MAX_TEAM_NAME)) {
            throw new IllegalArgumentException("a team name is between one and " + MAX_TEAM_NAME + " characters");
        }
        builders = Set.copyOf(builders);
    }

    public static ContestEntry alone(String contest, PlotId plot, UUID builder, Instant when) {
        return new ContestEntry(contest, plot, Set.of(builder), null, builder, when);
    }

    public static ContestEntry team(
            String contest, PlotId plot, Set<UUID> builders, String name, @Nullable UUID entrant, Instant when) {
        return new ContestEntry(contest, plot, builders, name, entrant, when);
    }

    public Optional<UUID> enteredBy() {
        return Optional.ofNullable(entrant).filter(builders::contains);
    }

    public Optional<String> team() {
        return Optional.ofNullable(teamName);
    }

    public boolean isTeam() {
        return teamName != null;
    }

    public boolean isBuiltBy(UUID player) {
        Objects.requireNonNull(player, "player");
        return builders.contains(player);
    }

    public ContestEntry with(UUID builder) {
        Objects.requireNonNull(builder, "builder");
        if (builders.contains(builder)) {
            return this;
        }
        Set<UUID> joined = new LinkedHashSet<>(builders);
        joined.add(builder);
        return new ContestEntry(contest, plot, joined, teamName, entrant, enteredAt);
    }

    public Optional<ContestEntry> without(UUID builder) {
        Objects.requireNonNull(builder, "builder");
        if (!builders.contains(builder)) {
            return Optional.of(this);
        }
        Set<UUID> left = new LinkedHashSet<>(builders);
        left.remove(builder);
        return left.isEmpty()
                ? Optional.empty()
                : Optional.of(new ContestEntry(contest, plot, left, teamName, entrant, enteredAt));
    }
}
