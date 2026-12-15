package com.uxplima.plots.domain.contest;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record Judging(
        double publicShare,
        double juryShare,
        Duration mustHaveStoodFor,
        String juryPermission,
        Set<UUID> jury,
        List<String> categories) {

    private static final double SLACK = 0.0001d;

    public Judging {
        Objects.requireNonNull(mustHaveStoodFor, "mustHaveStoodFor");
        Objects.requireNonNull(juryPermission, "juryPermission");
        Objects.requireNonNull(jury, "jury");
        Objects.requireNonNull(categories, "categories");
        jury = Set.copyOf(jury);
        categories = List.copyOf(categories);
        if (publicShare < 0.0d || juryShare < 0.0d) {
            throw new IllegalArgumentException("a share of the score cannot be negative");
        }
        if (Math.abs(publicShare + juryShare - 1.0d) > SLACK) {
            throw new IllegalArgumentException(
                    "the public and jury shares have to add up to 1, got " + (publicShare + juryShare));
        }
        if (mustHaveStoodFor.isNegative()) {
            throw new IllegalArgumentException("a dwell time cannot be " + mustHaveStoodFor);
        }
    }

    public boolean publicVotes() {
        return publicShare > 0.0d;
    }

    public boolean juryVotes() {
        return juryShare > 0.0d;
    }

    public boolean namesAJury() {
        return !juryPermission.isBlank() || !jury.isEmpty();
    }

    public boolean isNamed(UUID player) {
        Objects.requireNonNull(player, "player");
        return jury.contains(player);
    }

    public double scoreOf(double publicAverage, double juryAverage) {
        return publicAverage * publicShare + juryAverage * juryShare;
    }
}
