package com.uxplima.plots.domain.archive;

import java.time.Instant;
import java.util.Comparator;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import com.uxplima.plots.domain.contest.ArchivedBuild;

public enum HallSort {
    NEWEST,

    OLDEST,

    PLACE,

    SCORE;

    public static final HallSort DEFAULT = NEWEST;

    public static Optional<HallSort> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (HallSort sort : values()) {
            if (sort.name().equals(wanted)) {
                return Optional.of(sort);
            }
        }
        return Optional.empty();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Comparator<ArchivedBuild> best(Function<ArchivedBuild, Instant> closedAt) {
        Objects.requireNonNull(closedAt, "closedAt");
        Comparator<ArchivedBuild> by =
                switch (this) {
                    case NEWEST -> Comparator.comparing(closedAt).reversed();
                    case OLDEST -> Comparator.comparing(closedAt);
                    case PLACE -> Comparator.comparingInt(ArchivedBuild::place);
                    case SCORE ->
                        Comparator.comparingDouble(ArchivedBuild::score).reversed();
                };
        return by.thenComparing(ArchivedBuild::contest).thenComparingInt(ArchivedBuild::place);
    }
}
