package com.uxplima.plots.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.NullMarked;

/**
 * An owner opening their plot for an hour so friends can build on it.
 *
 * <p>The point of it is that nothing is remembered. Trusting somebody is a decision an owner has to undo,
 * and every owner in this market has a member list full of people they invited once two years ago. A
 * session ends by itself, and when it does the rights are gone with no list to tidy.
 *
 * <p>So a guest is never a member. The two answers live in different places on purpose: {@link Plot} holds
 * who was trusted, this holds who happens to be building right now, and nothing here can write to the plot
 * even by accident.
 *
 * <p>A session is not stored. It lives for a length an operator caps and then it is over, and a server that
 * restarts mid session ends it: rights that survived a restart would be rights nobody remembers granting,
 * which is the exact thing this exists to avoid.
 *
 * @param plot which plot is open
 * @param owner who opened it, which is who may close it
 * @param guests who has joined, never including the owner
 * @param opened when it started
 * @param length how long it runs for
 */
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

    /** A session the moment it is opened, with nobody in it yet. */
    public static BuildSession opened(PlotId plot, UUID owner, Instant when, Duration length) {
        return new BuildSession(plot, owner, Set.of(), when, length);
    }

    /** When it is over. */
    public Instant endsAt() {
        return opened.plus(length);
    }

    /** Whether it is still running at {@code now}. */
    public boolean isOpen(Instant now) {
        Objects.requireNonNull(now, "now");
        return now.isBefore(endsAt());
    }

    /** How long is left, which is never negative. */
    public Duration leftAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Duration left = Duration.between(now, endsAt());
        return left.isNegative() ? Duration.ZERO : left;
    }

    /**
     * Whether {@code player} may build here because of this session.
     *
     * <p>Only while it runs, and never the owner: the owner may already build on their own plot and
     * answering yes here would hide the day this stopped working.
     */
    public boolean admits(UUID player, Instant now) {
        Objects.requireNonNull(player, "player");
        return isOpen(now) && guests.contains(player);
    }

    /** The same session with {@code player} building, which is itself when they already are. */
    public BuildSession withGuest(UUID player) {
        Objects.requireNonNull(player, "player");
        if (guests.contains(player)) {
            return this;
        }
        Set<UUID> joined = new LinkedHashSet<>(guests);
        joined.add(player);
        return new BuildSession(plot, owner, joined, opened, length);
    }

    /** The same session without {@code player}, which is itself when they were not in it. */
    public BuildSession withoutGuest(UUID player) {
        Objects.requireNonNull(player, "player");
        if (!guests.contains(player)) {
            return this;
        }
        Set<UUID> left = new LinkedHashSet<>(guests);
        left.remove(player);
        return new BuildSession(plot, owner, left, opened, length);
    }

    /** The same session ended now, which is what closing one early is. */
    public BuildSession endedAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Duration ran = Duration.between(opened, now);
        // A session closed in the second it opened still has to have run for something, or it would be a
        // length of zero and no session can be that. One second is the smallest honest answer.
        return new BuildSession(
                plot, owner, guests, opened, ran.isZero() || ran.isNegative() ? Duration.ofSeconds(1) : ran);
    }
}
