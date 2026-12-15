package com.uxplima.plots.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.expiry.Dormancy;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class InactivePlots {

    public record Dormant(Plot plot, Dormancy.State state, Instant lastSeen) {

        public Dormant {
            Objects.requireNonNull(plot, "plot");
            Objects.requireNonNull(state, "state");
            Objects.requireNonNull(lastSeen, "lastSeen");
        }
    }

    private final PlotRepository plots;
    private final Function<UUID, Instant> lastSeen;
    private final Supplier<Dormancy> rules;
    private final Clock clock;

    public InactivePlots(
            PlotRepository plots, Function<UUID, Instant> lastSeen, Supplier<Dormancy> rules, Clock clock) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.lastSeen = Objects.requireNonNull(lastSeen, "lastSeen");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public boolean isOn() {
        return rules.get().isOn();
    }

    public Dormancy.State stateOf(Plot plot) {
        Objects.requireNonNull(plot, "plot");
        Instant seen = lastSeen.apply(plot.owner());
        return rules.get().stateAt(seen, clock.instant());
    }

    public List<Dormant> expired() {
        return dormant(Dormancy.State.EXPIRED);
    }

    public Optional<Dormant> stillExpired(PlotId id) {
        Objects.requireNonNull(id, "id");
        Dormancy current = rules.get();
        if (!current.isOn()) {
            return Optional.empty();
        }
        return plots.find(id).flatMap(plot -> {
            Instant seen = lastSeen.apply(plot.owner());
            return current.stateAt(seen, clock.instant()) == Dormancy.State.EXPIRED
                    ? Optional.of(new Dormant(plot, Dormancy.State.EXPIRED, seen))
                    : Optional.empty();
        });
    }

    public List<Dormant> warned() {
        return dormant(Dormancy.State.WARNED);
    }

    public List<Dormant> waitingFor(UUID player) {
        Objects.requireNonNull(player, "player");
        return waitingFor(player, lastSeen.apply(player));
    }

    public List<Dormant> buildingOn(UUID member) {
        Objects.requireNonNull(member, "member");
        Instant now = clock.instant();
        Dormancy current = rules.get();
        if (!current.isOn()) {
            return List.of();
        }
        List<Dormant> found = new ArrayList<>();
        for (Plot plot : plots.all()) {
            if (!plot.isMember(member) || plot.isOwner(member)) {
                continue;
            }
            Instant seen = lastSeen.apply(plot.owner());
            Dormancy.State state = current.stateAt(seen, now);
            if (state != Dormancy.State.ACTIVE) {
                found.add(new Dormant(plot, state, seen));
            }
        }
        found.sort(Comparator.comparing(Dormant::lastSeen));
        return List.copyOf(found);
    }

    public List<Dormant> waitingFor(UUID player, Instant seen) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(seen, "seen");
        Instant now = clock.instant();
        Dormancy current = rules.get();
        List<Dormant> found = new ArrayList<>();
        for (Plot plot : plots.ownedBy(player)) {
            Dormancy.State state = current.stateAt(seen, now);
            if (state != Dormancy.State.ACTIVE) {
                found.add(new Dormant(plot, state, seen));
            }
        }
        return List.copyOf(found);
    }

    private List<Dormant> dormant(Dormancy.State wanted) {
        Instant now = clock.instant();
        Dormancy current = rules.get();
        if (!current.isOn()) {
            return List.of();
        }
        List<Dormant> found = new ArrayList<>();
        for (Plot plot : plots.all()) {
            Instant seen = lastSeen.apply(plot.owner());
            if (current.stateAt(seen, now) == wanted) {
                found.add(new Dormant(plot, wanted, seen));
            }
        }
        found.sort(Comparator.comparing(Dormant::lastSeen));
        return List.copyOf(found);
    }
}
