package com.uxplima.plots.adapter.inbound;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.adapter.outbound.contest.ContestFiles;
import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import org.jspecify.annotations.NullMarked;

/**
 * Whether a plot may not be touched because it is being judged.
 *
 * <p>The one answer to requirement 53, asked by everything that changes a plot: a block placed, a block
 * broken, a reset, a snapshot restored, a template applied. Without it an entrant repairs their build while
 * people are voting on it, which is the oldest way to win a contest in this market and the one every
 * competitor leaves open.
 *
 * <p>From the moment building ends until judging closes. Not while building, because that is what building
 * is for, and not after it closes, because the contest is over and the plot is the owner's again.
 *
 * <p>It reads two maps and a clock. The entries are in memory, the contests are in memory, and the phase is
 * worked out rather than stored, so this is safe to ask on the region thread a block event arrives on,
 * which is the only thread it is ever asked on.
 */
@NullMarked
public final class ContestFreeze {

    private final ContestEntryRepository entries;
    private final ContestFiles contests;
    private final Clock clock;

    /**
     * Plots a member of staff has let go of by hand.
     *
     * <p>In memory and never written down, which is the honest shape for it. An unlock is somebody with a
     * node deciding that this one entry has to be touched now: to undo griefing, to fix a build a plugin
     * broke, to let an entrant out of a contest they were entered into by mistake. It is a decision about
     * this afternoon and not a fact about the contest, so it does not outlive the server that was asked.
     *
     * <p>Bounded by how many plots staff have unlocked since the last restart, which on any server is a
     * number you could count on one hand.
     */
    private final java.util.Set<PlotId> letGo = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Whether the run of a contest that began at a moment has been settled, which the result store knows. */
    @FunctionalInterface
    public interface Settlement {
        boolean settled(String contest, java.time.Instant since);
    }

    /**
     * Whether a closed run has been paid, photographed and let go.
     *
     * <p>Requirement sixty three takes the winner's picture at the moment judging closes. The freeze ended at
     * that moment by the clock, and the settlement that takes the picture comes round once a minute: the
     * owner had that minute, and the time the picture itself takes, to change the build that won before the
     * archive saw it. So a closed run stays frozen until it is settled.
     */
    private final Settlement settlement;

    /**
     * Which contest's archive is photographing a plot right now, if any.
     *
     * <p>The settlement forgets a run's entries as soon as it has paid them, which is before the picture is
     * finished. Without this the freeze lifted with the entry, halfway through the picture.
     */
    private final java.util.function.Function<PlotId, Optional<String>> archiving;

    /**
     * The build a square belongs to.
     *
     * <p>An entry is written on a merged build's root, and a block event names the square it happened on. Asked
     * by square, every square of an entered merge but the root was open to its owner while people voted.
     */
    private final java.util.function.UnaryOperator<PlotId> buildOf;

    public ContestFreeze(
            ContestEntryRepository entries,
            ContestFiles contests,
            Clock clock,
            Settlement settlement,
            java.util.function.Function<PlotId, Optional<String>> archiving) {
        this(entries, contests, clock, settlement, archiving, java.util.function.UnaryOperator.identity());
    }

    /** The same, reading any square of a merged build as the build, which is what an entry is written on. */
    public ContestFreeze(
            ContestEntryRepository entries,
            ContestFiles contests,
            Clock clock,
            Settlement settlement,
            java.util.function.Function<PlotId, Optional<String>> archiving,
            java.util.function.UnaryOperator<PlotId> buildOf) {
        this.buildOf = Objects.requireNonNull(buildOf, "buildOf");
        this.settlement = Objects.requireNonNull(settlement, "settlement");
        this.archiving = Objects.requireNonNull(archiving, "archiving");
        this.entries = Objects.requireNonNull(entries, "entries");
        this.contests = Objects.requireNonNull(contests, "contests");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Whether this plot is frozen right now. */
    public boolean isFrozen(PlotId plot) {
        return frozenBy(plot).isPresent();
    }

    /**
     * Let go of one plot, whatever the contest says.
     *
     * <p>Requirement fifty three freezes an entry so that nobody repairs their build while people vote on
     * it, and that is right nearly always. The times it is not are the times somebody has to be able to
     * say so: a griefed entry, a build a plugin broke, an entrant entered by mistake. A rule with no way
     * out is a rule an operator works around by deleting the contest.
     *
     * @return whether it was locked, so the person asking is told which of the two things happened
     */
    public boolean unlock(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return isFrozen(plot) && letGo.add(buildOf.apply(plot));
    }

    /** Put the lock back, which is what somebody does when they have finished. */
    public boolean relock(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return letGo.remove(buildOf.apply(Objects.requireNonNull(plot, "plot")));
    }

    /** How many plots are being held open by hand, which the doctor reports. */
    public int letGo() {
        return letGo.size();
    }

    /**
     * Which contest is holding this plot, when one is.
     *
     * <p>The contest is handed back rather than a yes, because whatever was refused has to say which
     * contest and when it ends. "You may not build here" with no reason is a support ticket.
     */
    public Optional<ContestSpec> frozenBy(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        PlotId build = buildOf.apply(plot);
        if (letGo.contains(build)) {
            return Optional.empty();
        }
        Optional<ContestSpec> photographed = archiving.apply(build).flatMap(contests::find);
        if (photographed.isPresent()) {
            return photographed;
        }
        Optional<ContestEntry> entry = entries.entryOn(build);
        if (entry.isEmpty()) {
            return Optional.empty();
        }
        Optional<ContestSpec> contest = contests.find(entry.get().contest());
        if (contest.isEmpty()) {
            // The file is gone and the entry is not. Nothing is frozen, because a contest nobody can read
            // has no phases: an operator who deleted the file has ended it, whatever the rows say.
            return Optional.empty();
        }
        ContestPhase phase = contest.get().phaseAt(clock.instant());
        if (phase.entriesAreFrozen()) {
            return contest;
        }
        // Closed and not yet settled: judging is over and the picture of what won has not been taken.
        boolean waiting = phase == ContestPhase.CLOSED
                && !settlement.settled(contest.get().id(), contest.get().runStartedAt(clock.instant()));
        return waiting ? contest : Optional.empty();
    }
}
