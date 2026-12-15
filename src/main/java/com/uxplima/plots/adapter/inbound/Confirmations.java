package com.uxplima.plots.adapter.inbound;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class Confirmations {

    private static final Duration WINDOW = Duration.ofSeconds(15L);

    private final Clock clock;
    private final Map<UUID, Map<String, Instant>> asked = new ConcurrentHashMap<>();

    public Confirmations() {
        this(Clock.systemUTC());
    }

    public Confirmations(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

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

    public void answered(UUID player, String what) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(what, "what");
        asked.computeIfAbsent(player, key -> new ConcurrentHashMap<>()).put(what, clock.instant());
    }

    public void forget(UUID player) {
        asked.remove(Objects.requireNonNull(player, "player"));
    }
}
