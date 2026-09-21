package com.uxplima.plots.adapter.inbound;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.EntryMode;
import org.jspecify.annotations.NullMarked;

/**
 * Whether somebody may build on a plot a contest handed them.
 *
 * <p>A handed out plot is nobody's. It is not claimed, on purpose, so every ordinary question about it
 * answers "unclaimed" and the entrant would be refused their own contest entry. This is the answer to that
 * one case, and it is deliberately narrow: the plot is in a contest's pool, the asker is on the entry
 * standing on it, and the contest is in a phase where building is the point.
 *
 * <p>Asked from a block event, so it reads two maps and a clock and nothing else. The entries are in
 * memory, the contests are in memory, and a phase is worked out rather than stored.
 *
 * <p>It grants building and nothing more. Somebody with a contest plot may put blocks down on it; there is
 * no owner to have settings, no chest that is anybody's, and nothing to trust anybody else with.
 */
@NullMarked
public final class ContestGround {

    private final ContestEntryRepository entries;
    private final Supplier<Iterable<ContestSpec>> contests;
    private final Clock clock;

    public ContestGround(ContestEntryRepository entries, Supplier<Iterable<ContestSpec>> contests, Clock clock) {
        this.entries = Objects.requireNonNull(entries, "entries");
        this.contests = Objects.requireNonNull(contests, "contests");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Whether this player is building on ground a contest gave them, right now. */
    public boolean admits(UUID player, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");

        Optional<ContestEntry> entry = entries.entryOn(plot);
        if (entry.isEmpty() || !entry.get().isBuiltBy(player)) {
            return false;
        }
        return specOf(entry.get().contest())
                .filter(contest -> contest.mode() == EntryMode.FRESH_PLOT)
                .filter(contest ->
                        contest.ground().map(pool -> pool.holds(plot)).orElse(false))
                .map(contest -> isBuildingTime(contest.phaseAt(clock.instant())))
                .orElse(false);
    }

    /**
     * Whether the pool this plot belongs to is one somebody may still be building on.
     *
     * <p>Entries open before building does, and an entrant handed a plot the day the contest is announced
     * should be able to start. Judging and everything after it are refused here as well as by the freeze:
     * the freeze is about a plot being voted on, this is about a plot the contest no longer owes anybody.
     */
    private static boolean isBuildingTime(ContestPhase phase) {
        return phase == ContestPhase.ANNOUNCED || phase == ContestPhase.BUILDING;
    }

    private Optional<ContestSpec> specOf(String id) {
        for (ContestSpec contest : contests.get()) {
            if (contest.id().equals(id)) {
                return Optional.of(contest);
            }
        }
        return Optional.empty();
    }
}
