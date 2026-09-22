package com.uxplima.plots.adapter.inbound;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.VisitPolicy;
import com.uxplima.plots.domain.contest.Afterwards;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.FreshPlots;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * What becomes of the ground a contest handed out, once it is over.
 *
 * <p>The contest's own file decides, and there are two answers. The ground goes back so the next contest
 * can use it, or the entrant keeps what they made.
 *
 * <p>This runs after the archive has taken its picture and not before. That order is the whole reason
 * returning ground to the pool is safe to offer: the build that won is on disk before anything is cleared,
 * and the hall of fame can stand it up years after the grass grew back.
 *
 * <p>Leaving a plot with its entrant is the one place in this plugin where a contest changes who owns a
 * plot. It happens once, at the end, because the operator wrote it in the file. The entrant's plot limit is
 * not asked: a prize the server decided to give is not a prize the server then takes back for being the
 * eleventh.
 */
@NullMarked
public final class ContestGroundReturn {

    /**
     * Putting a plot back the way the generator made it.
     *
     * <p>A seam rather than the work queue itself, so what is and is not cleared can be proved without a
     * world. The composition root binds it to the queue's reset.
     */
    @FunctionalInterface
    public interface Ground {
        void reset(PlotId plot, PlotWorldSpec world, java.util.function.Consumer<Boolean> finished);
    }

    private final ContestEntryRepository entries;
    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final Ground operations;
    private final Clock clock;
    private final Logger logger;

    public ContestGroundReturn(
            ContestEntryRepository entries,
            PlotRepository plots,
            PlotWorlds worlds,
            Ground operations,
            Clock clock,
            Logger logger) {
        this.entries = Objects.requireNonNull(entries, "entries");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Settle up the ground of one contest. */
    public void settle(ContestSpec contest) {
        Objects.requireNonNull(contest, "contest");
        FreshPlots pool = contest.ground().orElse(null);
        if (pool == null) {
            // It handed out nothing, so there is nothing of its own to hand back. Every plot in it belongs
            // to whoever it belonged to before, which is what an own-plot contest promises.
            return;
        }
        for (ContestEntry entry : List.copyOf(entries.of(contest.id()))) {
            if (!pool.holds(entry.plot())) {
                continue;
            }
            if (pool.afterwards() == Afterwards.LEAVE_WITH_THE_ENTRANT) {
                leave(entry);
            } else {
                clear(entry.plot());
            }
        }
    }

    /**
     * Give the plot to whoever built on it.
     *
     * <p>One entrant, because a plot has one owner. A team keeps its build under whoever entered it, and
     * everybody else on the team is written on as somebody who may build there, which is the closest thing
     * a plot can be to shared and is what the team already had.
     *
     * <p>Whoever entered it, and that sentence used to be a comment rather than the code. A team is a set
     * of builders and a set has no first, so the plot went to whichever id sorted first: stable across a
     * restart, and meaningless to the four people who built the thing. The setting that asks for this is
     * called leave with the entrant.
     *
     * <p>The old rule is still the fallback, for an entry written before the entrant was kept and for one
     * whose entrant has left the team. Both are a contest that is already over, and the end of it is not
     * the moment to refuse to hand a plot to anybody.
     */
    private void leave(ContestEntry entry) {
        if (plots.find(entry.plot()).isPresent()) {
            // Somebody claimed it while the contest ran, which the hand-out refuses to allow and a staff
            // command could still do. Left exactly as it is: taking a plot off whoever holds it now would be
            // the plugin choosing between two people, and it has no business doing that.
            logger.warn("event=contest_ground_already_claimed contest={} plot={}", entry.contest(), entry.plot());
            return;
        }
        UUID keeper = entry.enteredBy()
                .orElseGet(() -> entry.builders().stream()
                        // Whichever of them sorts first, so the same team gets the same keeper however the set
                        // happened to be built. An arbitrary owner would be a different owner after a restart,
                        // which is not something to hand somebody as a prize.
                        .min(java.util.Comparator.comparing(UUID::toString))
                        .orElseThrow());
        // The same gate a claim here would give it. A prize plot that arrived open in a world whose
        // plots start closed would be the one plot on the server nobody had decided about.
        Plot given = Plot.claimedBy(
                entry.plot(),
                keeper,
                clock.instant(),
                worlds.find(entry.plot().world())
                        .map(PlotWorldSpec::visitPolicy)
                        .orElse(VisitPolicy.DEFAULT));
        for (UUID member : entry.builders()) {
            if (!member.equals(keeper)) {
                given = given.withMember(member, java.util.Set.of(com.uxplima.plots.domain.TrustGrade.BUILD));
            }
        }
        plots.save(given);
    }

    /**
     * Put a plot back the way the generator made it, so the next contest can use it.
     *
     * <p>Only when nobody holds it. A pool plot somebody claimed while the contest ran, which the hand out
     * refuses and a staff command can still do, was reset with the rest: the ground went back to the pool
     * with that person's build on it and came out of the reset as grass. Leaving it with the entrant already
     * asked this, and the answer that destroys something was the one that did not.
     */
    private void clear(PlotId plot) {
        if (plots.find(plot).isPresent()) {
            logger.warn("event=contest_ground_already_claimed plot={}", plot);
            return;
        }
        Optional<PlotWorldSpec> world = worlds.find(plot.world());
        if (world.isEmpty()) {
            logger.warn("event=contest_ground_world_missing plot={}", plot);
            return;
        }
        operations.reset(plot, world.get(), finished -> {
            if (!Boolean.TRUE.equals(finished)) {
                logger.warn("event=contest_ground_not_cleared plot={}", plot);
            }
        });
    }
}
