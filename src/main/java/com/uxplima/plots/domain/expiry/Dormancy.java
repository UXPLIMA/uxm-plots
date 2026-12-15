package com.uxplima.plots.domain.expiry;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record Dormancy(Duration warnAfter, Duration expireAfter, Duration tellEvery, boolean releaseAutomatically) {

    public enum State {
        ACTIVE,

        WARNED,

        EXPIRED
    }

    public static final Dormancy DEFAULT =
            new Dormancy(Duration.ofDays(30), Duration.ofDays(90), Duration.ofHours(24), false);

    public Dormancy {
        Objects.requireNonNull(warnAfter, "warnAfter");
        Objects.requireNonNull(tellEvery, "tellEvery");
        Objects.requireNonNull(expireAfter, "expireAfter");
        if (warnAfter.isNegative() || expireAfter.isNegative()) {
            throw new IllegalArgumentException("a length of absence cannot be negative");
        }
        if (!expireAfter.isZero() && expireAfter.compareTo(warnAfter) < 0) {
            throw new IllegalArgumentException("a plot cannot be marked before its owner has been warned");
        }
    }

    public boolean isOn() {
        return !expireAfter.isZero();
    }

    public State stateAt(Instant lastSeen, Instant now) {
        Objects.requireNonNull(lastSeen, "lastSeen");
        Objects.requireNonNull(now, "now");
        if (!isOn()) {
            return State.ACTIVE;
        }
        Duration away = Duration.between(lastSeen, now);
        if (away.compareTo(expireAfter) >= 0) {
            return State.EXPIRED;
        }
        if (!warnAfter.isZero() && away.compareTo(warnAfter) >= 0) {
            return State.WARNED;
        }
        return State.ACTIVE;
    }

    public Optional<Duration> leftAt(Instant lastSeen, Instant now) {
        Objects.requireNonNull(lastSeen, "lastSeen");
        Objects.requireNonNull(now, "now");
        if (stateAt(lastSeen, now) != State.WARNED) {
            return Optional.empty();
        }
        Duration left = expireAfter.minus(Duration.between(lastSeen, now));
        return left.isNegative() ? Optional.empty() : Optional.of(left);
    }

    public Instant expiresAt(Instant lastSeen) {
        Objects.requireNonNull(lastSeen, "lastSeen");
        return lastSeen.plus(expireAfter);
    }
}
