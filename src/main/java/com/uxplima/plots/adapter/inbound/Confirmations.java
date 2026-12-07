package com.uxplima.plots.adapter.inbound;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.NullMarked;

/**
 * Asking twice before something that cannot be undone.
 *
 * <p>A reset takes down a month of building and there is no way back. A confirmation window costs somebody
 * who meant it one keystroke and stops somebody who did not, which is the right trade for exactly the verbs
 * that destroy something.
 *
 * <p>The window is short on purpose. A player who typed the command, walked away and came back should be
 * asked again rather than finding that their second thought counted as agreement.
 */
@NullMarked
public final class Confirmations {

    /** How long an answer stands. */
    private static final Duration WINDOW = Duration.ofSeconds(15L);

    private final Clock clock;
    private final Map<UUID, Map<String, Instant>> asked = new ConcurrentHashMap<>();

    public Confirmations() {
        this(Clock.systemUTC());
    }

    public Confirmations(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Whether this is the second time they have asked for the same thing.
     *
     * @return false the first time, which is when the caller asks them to confirm, and true the second
     */
    public boolean confirmed(UUID player, String what) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(what, "what");
        Instant now = clock.instant();
        Map<String, Instant> theirs = asked.computeIfAbsent(player, key -> new ConcurrentHashMap<>());
        Instant first = theirs.get(what);
        if (first != null && first.plus(WINDOW).isAfter(now)) {
            theirs.remove(what);
            return true;
        }
        theirs.put(what, now);
        return false;
    }

    /**
     * Count an answer given somewhere else as the first time, so the next {@link #confirmed} is the second.
     *
     * <p>A window asks in a yes and no window of its own and then runs the command. Asking again in the chat
     * after a player clicked yes would be asking a question they have already answered.
     */
    public void answered(UUID player, String what) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(what, "what");
        asked.computeIfAbsent(player, key -> new ConcurrentHashMap<>()).put(what, clock.instant());
    }

    /** Forget a player, which a quit does. */
    public void forget(UUID player) {
        asked.remove(Objects.requireNonNull(player, "player"));
    }
}
