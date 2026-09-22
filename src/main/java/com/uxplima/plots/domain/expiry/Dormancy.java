package com.uxplima.plots.domain.expiry;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * How long an owner may be away before their plot is anybody else's business.
 *
 * <p>Two lengths and a switch. The first is when they are warned, the second is when the plot is marked,
 * and the switch decides whether being marked is the end of it or whether the plugin takes the plot back.
 * The switch is off in the shipped file, and that is not timidity: a plugin that deletes a build because
 * somebody was ill for a month is a plugin that gets uninstalled the first time it happens.
 *
 * <p>Worked out from when the owner was last seen, every time anybody asks, and never stored. So a server
 * that was down for a fortnight comes back with the right answer about every plot, and there is no column
 * that has to be swept.
 *
 * @param warnAfter how long away before they are told
 * @param expireAfter how long away before the plot is marked
 * @param releaseAutomatically whether a marked plot is taken back rather than shown to a member of staff
 */
public record Dormancy(Duration warnAfter, Duration expireAfter, Duration tellEvery, boolean releaseAutomatically) {

    /** Where a plot's owner has got to. */
    public enum State {

        /** They have been about. Nothing is said and nothing is marked. */
        ACTIVE,

        /** They have been away long enough to be told, and their plot is still entirely theirs. */
        WARNED,

        /** They have been away long enough for the plot to be somebody's decision. */
        EXPIRED
    }

    /**
     * What ships: warned after a month, marked after three, told about once a day, and nothing taken.
     */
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

    /** Whether this server expires plots at all. A zero length turns the whole thing off. */
    public boolean isOn() {
        return !expireAfter.isZero();
    }

    /** Where an owner who was last seen {@code lastSeen} has got to at {@code now}. */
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

    /**
     * How long a warned owner has left, or nothing when there is nothing to count down to.
     *
     * <p>Nothing while they are active as well as once they have expired. An active owner being told how
     * long they have would be a plugin nagging somebody who logged in yesterday.
     */
    public Optional<Duration> leftAt(Instant lastSeen, Instant now) {
        Objects.requireNonNull(lastSeen, "lastSeen");
        Objects.requireNonNull(now, "now");
        if (stateAt(lastSeen, now) != State.WARNED) {
            return Optional.empty();
        }
        Duration left = expireAfter.minus(Duration.between(lastSeen, now));
        return left.isNegative() ? Optional.empty() : Optional.of(left);
    }

    /** When a plot whose owner was last seen at {@code lastSeen} is marked. */
    public Instant expiresAt(Instant lastSeen) {
        Objects.requireNonNull(lastSeen, "lastSeen");
        return lastSeen.plus(expireAfter);
    }
}
