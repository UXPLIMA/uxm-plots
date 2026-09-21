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

    public ContestFreeze(ContestEntryRepository entries, ContestFiles contests, Clock clock) {
        this.entries = Objects.requireNonNull(entries, "entries");
        this.contests = Objects.requireNonNull(contests, "contests");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Whether this plot is frozen right now. */
    public boolean isFrozen(PlotId plot) {
        return frozenBy(plot).isPresent();
    }

    /**
     * Which contest is holding this plot, when one is.
     *
     * <p>The contest is handed back rather than a yes, because whatever was refused has to say which
     * contest and when it ends. "You may not build here" with no reason is a support ticket.
     */
    public Optional<ContestSpec> frozenBy(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        Optional<ContestEntry> entry = entries.entryOn(plot);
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
        return phase.entriesAreFrozen() ? contest : Optional.empty();
    }
}
