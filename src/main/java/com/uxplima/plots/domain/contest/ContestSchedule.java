package com.uxplima.plots.domain.contest;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record ContestSchedule(
        Instant announcedAt, Duration building, Duration locked, Duration judging, Repeat repeat) {

    public ContestSchedule {
        Objects.requireNonNull(announcedAt, "announcedAt");
        Objects.requireNonNull(building, "building");
        Objects.requireNonNull(locked, "locked");
        Objects.requireNonNull(judging, "judging");
        Objects.requireNonNull(repeat, "repeat");
        if (building.isNegative() || locked.isNegative() || judging.isNegative()) {
            throw new IllegalArgumentException("a contest phase cannot last less than no time at all");
        }
        if (building.isZero()) {
            throw new IllegalArgumentException("a contest with no building time is a contest nobody can enter");
        }
        if (judging.isZero()) {
            throw new IllegalArgumentException("a contest with no judging time is a contest nobody can vote in");
        }
    }

    public Instant buildingFrom() {
        return announcedAt;
    }

    public Instant lockedFrom() {
        return announcedAt.plus(building);
    }

    public Instant judgingFrom() {
        return lockedFrom().plus(locked);
    }

    public Instant closedFrom() {
        return judgingFrom().plus(judging);
    }

    public Duration wholeRun() {
        return building.plus(locked).plus(judging);
    }

    public ContestPhase phaseAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Instant at = shifted(now);
        if (at.isBefore(announcedAt)) {
            return ContestPhase.ANNOUNCED;
        }
        if (at.isBefore(lockedFrom())) {
            return ContestPhase.BUILDING;
        }
        if (at.isBefore(judgingFrom())) {
            return ContestPhase.LOCKED;
        }
        if (at.isBefore(closedFrom())) {
            return ContestPhase.JUDGING;
        }
        return ContestPhase.CLOSED;
    }

    public Optional<Instant> phaseEndsAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Instant at = shifted(now);
        Instant ends =
                switch (phaseAt(now)) {
                    case ANNOUNCED -> announcedAt;
                    case BUILDING -> lockedFrom();
                    case LOCKED -> judgingFrom();
                    case JUDGING -> closedFrom();
                    case CLOSED -> null;
                };
        if (ends == null) {
            return nextRunFrom(now).map(run -> run.announcedAt);
        }
        return Optional.of(ends.plus(Duration.between(at, now)));
    }

    public Optional<ContestSchedule> endingThePhaseNow(Instant now) {
        Objects.requireNonNull(now, "now");
        if (phaseAt(now) == ContestPhase.CLOSED && repeat.every().isEmpty()) {
            return Optional.empty();
        }
        return phaseEndsAt(now)
                .map(ends -> Duration.between(now, ends))
                .filter(left -> !left.isNegative())
                .map(left -> new ContestSchedule(announcedAt.minus(left), building, locked, judging, repeat));
    }

    public Duration phaseLeftAt(Instant now) {
        return phaseEndsAt(now)
                .map(ends -> Duration.between(now, ends))
                .filter(left -> !left.isNegative())
                .orElse(Duration.ZERO);
    }

    public double phaseLeftFractionAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Duration span = phaseSpanAt(now).orElse(null);
        if (span == null) {
            return phaseAt(now) == ContestPhase.CLOSED ? 0.0d : 1.0d;
        }
        double left = (double) phaseLeftAt(now).toMillis() / span.toMillis();
        return Math.clamp(left, 0.0d, 1.0d);
    }

    public Optional<Duration> phaseSpanAt(Instant now) {
        Objects.requireNonNull(now, "now");
        return switch (phaseAt(now)) {
            case ANNOUNCED, CLOSED -> Optional.empty();
            case BUILDING -> Optional.of(building);
            case LOCKED -> Optional.of(locked);
            case JUDGING -> Optional.of(judging);
        };
    }

    public Instant runStartedAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Optional<Duration> every = repeat.every();
        if (every.isEmpty()) {
            return announcedAt;
        }
        return announcedAt.plus(every.get().multipliedBy(runsBefore(now, every.get())));
    }

    public Optional<ContestSchedule> nextRunFrom(Instant now) {
        Objects.requireNonNull(now, "now");
        return repeat.every().map(every -> {
            long runs = runsBefore(now, every) + 1L;
            return new ContestSchedule(announcedAt.plus(every.multipliedBy(runs)), building, locked, judging, repeat);
        });
    }

    private Instant shifted(Instant now) {
        Optional<Duration> every = repeat.every();
        if (every.isEmpty() || now.isBefore(announcedAt)) {
            return now;
        }
        return now.minus(every.get().multipliedBy(runsBefore(now, every.get())));
    }

    private long runsBefore(Instant now, Duration every) {
        if (now.isBefore(announcedAt) || every.isZero()) {
            return 0L;
        }
        return Duration.between(announcedAt, now).toSeconds() / every.toSeconds();
    }
}
