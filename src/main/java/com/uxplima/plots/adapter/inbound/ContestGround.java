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
