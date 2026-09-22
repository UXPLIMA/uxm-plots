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

/**
 * Which plots belong to somebody who has stopped coming.
 *
 * <p>The answer is the clock and when the owner was last seen, and nothing else. Nothing is stored, nothing
 * is marked in a table, and there is no sweep that has to keep a column right: a server that was down for a
 * fortnight comes back knowing exactly which plots have expired, because it works it out rather than
 * remembering it.
 *
 * <p>Expiring is not taking. A plot whose owner has been away for three months is a plot a member of staff
 * should look at, and what happens to it is theirs to decide unless the operator has said otherwise. Every
 * competitor deletes, and every one of them has a support thread about the player who was ill for a month.
 */
@NullMarked
public final class InactivePlots {

    /** One plot and where its owner has got to. */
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

    /**
     * @param lastSeen when this player was last on the server, which only the server knows
     */
    public InactivePlots(
            PlotRepository plots, Function<UUID, Instant> lastSeen, Supplier<Dormancy> rules, Clock clock) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.lastSeen = Objects.requireNonNull(lastSeen, "lastSeen");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Whether this server marks anything at all.
     *
     * <p>Asked because an empty list has two meanings and they are not the same. Nothing marked because
     * everybody came back is a server working; nothing marked because the period is zero is a server that
     * will never mark anything, and an operator who cannot tell those apart reads the first as the second
     * and goes looking for the defect.
     */
    public boolean isOn() {
        return rules.get().isOn();
    }

    /** Where one plot's owner has got to. */
    public Dormancy.State stateOf(Plot plot) {
        Objects.requireNonNull(plot, "plot");
        Instant seen = lastSeen.apply(plot.owner());
        return rules.get().stateAt(seen, clock.instant());
    }

    /**
     * Every plot whose owner has been away long enough to be marked, longest away first.
     *
     * <p>Longest first because that is the order a member of staff wants to work through: the plot nobody
     * has touched for a year is the one worth freeing, and the one that expired this morning can wait.
     */
    public List<Dormant> expired() {
        return dormant(Dormancy.State.EXPIRED);
    }

    /**
     * The plot as it stands now, when it is still marked: still claimed, and its owner still away.
     *
     * <p>Asked at the moment a plot is taken, and not only when the list was drawn. A member of staff works
     * from a window drawn a minute ago and a release waits for its picture to be written, and in either gap
     * the owner can log back in. A plot taken from somebody who has just come home is exactly what marking
     * rather than taking exists to prevent.
     */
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

    /** Every plot whose owner has been warned and has not come back. */
    public List<Dormant> warned() {
        return dormant(Dormancy.State.WARNED);
    }

    /**
     * What one player should be told when they arrive, or nothing when they have nothing to hear.
     *
     * <p>Their plots, and how long the closest one has. A player who logs in to a list of six warnings
     * closes the chat; one who is told the nearest date does something about it.
     */
    public List<Dormant> waitingFor(UUID player) {
        Objects.requireNonNull(player, "player");
        return waitingFor(player, lastSeen.apply(player));
    }

    /**
     * The plots this player builds on whose owners have been away long enough to be warned.
     *
     * <p>An owner who is online is active, so the in game half of requirement seventy seven can never be
     * about their own plots. It is about the people building on somebody else's: they are online while the
     * owner is not, they stand to lose what they built, and they are the ones who can reach the owner or ask
     * staff before the plot is marked. Members only, not the owner, and nearest to being marked first.
     */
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

    /**
     * The same, as it stood for somebody last seen at {@code seen}.
     *
     * <p>For a player arriving. The server reads anybody online as seen this instant, so asked after they have
     * logged in, every plot of theirs is active and there is nothing to tell them. What they need to hear is
     * what their time away did, which is worked out from when they were last here before.
     */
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
