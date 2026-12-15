package com.uxplima.plots.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record BuildSession(PlotId plot, UUID owner, Set<UUID> guests, Instant opened, Duration length) {

    public BuildSession {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(guests, "guests");
        Objects.requireNonNull(opened, "opened");
        Objects.requireNonNull(length, "length");
        if (length.isZero() || length.isNegative()) {
            throw new IllegalArgumentException("a session cannot run for " + length);
        }
        if (guests.contains(owner)) {
            throw new IllegalArgumentException("the owner of " + plot + " cannot be a guest of their own session");
        }
        guests = Set.copyOf(guests);
    }

    public static BuildSession opened(PlotId plot, UUID owner, Instant when, Duration length) {
        return new BuildSession(plot, owner, Set.of(), when, length);
    }

    public Instant endsAt() {
        return opened.plus(length);
    }

    public boolean isOpen(Instant now) {
        Objects.requireNonNull(now, "now");
        return now.isBefore(endsAt());
    }

    public Duration leftAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Duration left = Duration.between(now, endsAt());
        return left.isNegative() ? Duration.ZERO : left;
    }

    public boolean admits(UUID player, Instant now) {
        Objects.requireNonNull(player, "player");
        return isOpen(now) && guests.contains(player);
    }

    public BuildSession withGuest(UUID player) {
        Objects.requireNonNull(player, "player");
        if (guests.contains(player)) {
            return this;
        }
        Set<UUID> joined = new LinkedHashSet<>(guests);
        joined.add(player);
        return new BuildSession(plot, owner, joined, opened, length);
    }

    public BuildSession withoutGuest(UUID player) {
        Objects.requireNonNull(player, "player");
        if (!guests.contains(player)) {
            return this;
        }
        Set<UUID> left = new LinkedHashSet<>(guests);
        left.remove(player);
        return new BuildSession(plot, owner, left, opened, length);
    }

    public BuildSession endedAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Duration ran = Duration.between(opened, now);
        return new BuildSession(
                plot, owner, guests, opened, ran.isZero() || ran.isNegative() ? Duration.ofSeconds(1) : ran);
    }
}
