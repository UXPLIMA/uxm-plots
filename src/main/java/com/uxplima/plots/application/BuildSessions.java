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

/**
 * Opening a plot for an hour, and everybody who joins while it lasts.
 *
 * <p>Held in memory and written nowhere. That is the feature rather than a shortcut: a session that
 * survived a restart would be build rights nobody remembers granting, which is the exact thing an owner
 * opens one to avoid. Every member list in this market is full of people who were trusted once for an
 * afternoon, and none of those owners has any idea who they are now.
 *
 * <p>Nothing here writes to the plot. Not "does not currently": it holds no way to. The repository is read
 * from to answer who owns what and never asked to save, and {@code NoSessionWritesToAPlotTest} fails the
 * build over a call that would.
 *
 * <p>One session per plot. A second open replaces the first rather than running beside it, because two
 * sessions on one plot with two lengths is a rule nobody could read off a screen.
 */
@NullMarked
public final class BuildSessions {

    /**
     * What the operator has decided about sessions.
     *
     * @param longest how long one may run. An owner who wants a friend building for a week wants the trust
     *     list, and this is the line between the two features
     * @param mostGuests how many may join one at a time
     */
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

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** The plot is open, and this is until when. */
        record Opened(BuildSession session) implements Outcome {}

        /** It is closed again, and these are the people who were building. */
        record Closed(BuildSession session) implements Outcome {}

        /** They are building here now. */
        record Joined(BuildSession session) implements Outcome {}

        /** They have stopped. */
        record Left(BuildSession session) implements Outcome {}

        /** Nobody owns this plot. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** Only the owner may open or close one. */
        record NotYours(Plot plot) implements Outcome {}

        /** Longer than the operator allows, and this is the longest. */
        record TooLong(Duration longest) implements Outcome {}

        /** There is no session on this plot right now. */
        record NotOpen(PlotId id) implements Outcome {}

        /** It is full. */
        record Full(int mostGuests) implements Outcome {}

        /**
         * The owner cannot be a guest of their own session, and neither can anybody already trusted.
         *
         * <p>Joining would give them nothing they did not have, and it would put them on a list that ends
         * in an hour, which reads as their trust ending with it.
         */
        record AlreadyBuilds(Plot plot) implements Outcome {}
    }

    private final PlotRepository plots;
    private final Supplier<Rules> rules;
    private final Clock clock;

    /** The open sessions, by plot. Nothing else knows they exist and nothing writes them down. */
    private final Map<PlotId, BuildSession> open = new ConcurrentHashMap<>();

    public BuildSessions(PlotRepository plots, Supplier<Rules> rules, Clock clock) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Open the plot for a while. */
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
        // Kept on the build, so its guests build on every square of a merge and not the one it was opened from.
        BuildSession session = BuildSession.opened(plot.id(), actor, clock.instant(), length);
        open.put(plot.id(), session);
        return new Outcome.Opened(session);
    }

    /** Close it early. */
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

    /** Start building on somebody's open plot. */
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

    /** Stop building on it. */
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

    /** Whether this player may build here because a session says so. */
    public boolean admits(UUID player, PlotId id) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(id, "id");
        return running(id)
                .map(session -> session.admits(player, clock.instant()))
                .orElse(false);
    }

    /** The session running on a plot, when one is. */
    public Optional<BuildSession> running(PlotId id) {
        Objects.requireNonNull(id, "id");
        // Asked by whichever square a block is on; kept under the build that square belongs to.
        BuildSession session = open.get(plots.find(id).map(Plot::id).orElse(id));
        if (session == null || !live(session, clock.instant())) {
            // Read as over the moment anybody asks, whether or not the sweep has been round. A rule that
            // depended on a timer would be a rule with a window where the rights outlive the session.
            //
            // Read, and not removed. This used to drop the session here, and a guest building when the time
            // ran out asks this on their next block: the sweep then found nothing and the people building
            // were never told it had ended. Removing and telling are the sweep's.
            return Optional.empty();
        }
        return Optional.of(session);
    }

    /**
     * Whether a session still stands: its time has not run out, and the plot is still the opener's.
     *
     * <p>A session is the owner's to give. An owner who opened their plot for two hours and sold it ten
     * minutes later left a stranger building on somebody else's plot, which the new owner never opened.
     */
    private boolean live(BuildSession session, Instant now) {
        return session.isOpen(now)
                && plots.find(session.plot())
                        .map(plot -> plot.isOwner(session.owner()))
                        .orElse(false);
    }

    /**
     * Every session running now, the one with the most time left first.
     *
     * <p>This is what a player joins from. Requirement forty six says they join from a menu, and a menu can
     * only offer what it can list. The longest to run comes first because it is the one worth walking to:
     * a session with two minutes left is over by the time anybody arrives.
     *
     * <p>Read off the clock like {@link #running}, so a session that ended a moment ago is not offered even
     * if the sweep has not been round yet.
     */
    public List<BuildSession> allOpen() {
        Instant now = clock.instant();
        return open.values().stream()
                .filter(session -> live(session, now))
                .sorted(java.util.Comparator.comparing(
                                (BuildSession session) -> session.opened().plus(session.length()))
                        .reversed())
                .toList();
    }

    /**
     * Drop the sessions that have run out, and say which they were.
     *
     * <p>The rights are already gone by the time this runs: {@link #running} answers off the clock. The
     * sweep exists so that the people who were building are told, and so the map does not grow.
     */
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

    /** How many sessions are running, which the doctor reports. */
    public int count() {
        return open.size();
    }
}
