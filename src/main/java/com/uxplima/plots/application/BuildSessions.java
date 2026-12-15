package com.uxplima.plots.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.BuildSession;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class BuildSessions {

    public record Rules(Duration longest, int mostGuests) {

        public Rules {
            Objects.requireNonNull(longest, "longest");
            if (longest.isZero() || longest.isNegative()) {
                throw new IllegalArgumentException("sessions.longest-minutes has to be a length of time");
            }
            if (mostGuests < 1) {
                throw new IllegalArgumentException("sessions.most-guests must be at least 1, got " + mostGuests);
            }
        }
    }

    @NullMarked
    public sealed interface Outcome {

        record Opened(BuildSession session) implements Outcome {}

        record Closed(BuildSession session) implements Outcome {}

        record Joined(BuildSession session) implements Outcome {}

        record Left(BuildSession session) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotYours(Plot plot) implements Outcome {}

        record TooLong(Duration longest) implements Outcome {}

        record NotOpen(PlotId id) implements Outcome {}

        record Full(int mostGuests) implements Outcome {}

        record AlreadyBuilds(Plot plot) implements Outcome {}
    }

    private final PlotRepository plots;
    private final Supplier<Rules> rules;
    private final Clock clock;

    private final Map<PlotId, BuildSession> open = new ConcurrentHashMap<>();

    public BuildSessions(PlotRepository plots, Supplier<Rules> rules, Clock clock) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Outcome open(UUID actor, PlotId id, Duration length) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(length, "length");

        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        if (!plot.isOwner(actor)) {
            return new Outcome.NotYours(plot);
        }
        Rules current = rules.get();
        if (length.isZero() || length.isNegative() || length.compareTo(current.longest()) > 0) {
            return new Outcome.TooLong(current.longest());
        }
        BuildSession session = BuildSession.opened(plot.id(), actor, clock.instant(), length);
        open.put(plot.id(), session);
        return new Outcome.Opened(session);
    }

    public Outcome close(UUID actor, PlotId id) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(id, "id");

        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        if (!held.get().isOwner(actor)) {
            return new Outcome.NotYours(held.get());
        }
        BuildSession session = running(id).orElse(null);
        if (session == null) {
            return new Outcome.NotOpen(id);
        }
        open.remove(session.plot());
        return new Outcome.Closed(session.endedAt(clock.instant()));
    }

    public Outcome join(UUID player, PlotId id) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(id, "id");

        BuildSession session = running(id).orElse(null);
        if (session == null) {
            return new Outcome.NotOpen(id);
        }
        Optional<Plot> held = plots.find(id);
        if (held.isPresent() && (held.get().isOwner(player) || held.get().may(player, TrustGrade.BUILD))) {
            return new Outcome.AlreadyBuilds(held.get());
        }
        Rules current = rules.get();
        if (!session.guests().contains(player) && session.guests().size() >= current.mostGuests()) {
            return new Outcome.Full(current.mostGuests());
        }
        BuildSession joined = session.withGuest(player);
        open.put(session.plot(), joined);
        return new Outcome.Joined(joined);
    }

    public Outcome leave(UUID player, PlotId id) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(id, "id");

        BuildSession session = running(id).orElse(null);
        if (session == null) {
            return new Outcome.NotOpen(id);
        }
        BuildSession left = session.withoutGuest(player);
        open.put(session.plot(), left);
        return new Outcome.Left(left);
    }

    public boolean admits(UUID player, PlotId id) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(id, "id");
        return running(id)
                .map(session -> session.admits(player, clock.instant()))
                .orElse(false);
    }

    public Optional<BuildSession> running(PlotId id) {
        Objects.requireNonNull(id, "id");
        BuildSession session = open.get(plots.find(id).map(Plot::id).orElse(id));
        if (session == null || !live(session, clock.instant())) {
            return Optional.empty();
        }
        return Optional.of(session);
    }

    private boolean live(BuildSession session, Instant now) {
        return session.isOpen(now)
                && plots.find(session.plot())
                        .map(plot -> plot.isOwner(session.owner()))
                        .orElse(false);
    }

    public List<BuildSession> allOpen() {
        Instant now = clock.instant();
        return open.values().stream()
                .filter(session -> live(session, now))
                .sorted(java.util.Comparator.comparing(
                                (BuildSession session) -> session.opened().plus(session.length()))
                        .reversed())
                .toList();
    }

    public List<BuildSession> sweep() {
        Instant now = clock.instant();
        List<BuildSession> over = new ArrayList<>();
        for (BuildSession session : List.copyOf(open.values())) {
            if (!live(session, now)) {
                open.remove(session.plot(), session);
                over.add(session);
            }
        }
        return List.copyOf(over);
    }

    public int count() {
        return open.size();
    }
}
