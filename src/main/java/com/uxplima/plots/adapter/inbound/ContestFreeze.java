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

@NullMarked
public final class ContestFreeze {

    private final ContestEntryRepository entries;
    private final ContestFiles contests;
    private final Clock clock;

    private final java.util.Set<PlotId> letGo = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @FunctionalInterface
    public interface Settlement {
        boolean settled(String contest, java.time.Instant since);
    }

    private final Settlement settlement;

    private final java.util.function.Function<PlotId, Optional<String>> archiving;

    private final java.util.function.UnaryOperator<PlotId> buildOf;

    public ContestFreeze(
            ContestEntryRepository entries,
            ContestFiles contests,
            Clock clock,
            Settlement settlement,
            java.util.function.Function<PlotId, Optional<String>> archiving) {
        this(entries, contests, clock, settlement, archiving, java.util.function.UnaryOperator.identity());
    }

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

    public boolean isFrozen(PlotId plot) {
        return frozenBy(plot).isPresent();
    }

    public boolean unlock(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return isFrozen(plot) && letGo.add(buildOf.apply(plot));
    }

    public boolean relock(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return letGo.remove(buildOf.apply(Objects.requireNonNull(plot, "plot")));
    }

    public int letGo() {
        return letGo.size();
    }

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
            return Optional.empty();
        }
        ContestPhase phase = contest.get().phaseAt(clock.instant());
        if (phase.entriesAreFrozen()) {
            return contest;
        }
        boolean waiting = phase == ContestPhase.CLOSED
                && !settlement.settled(contest.get().id(), contest.get().runStartedAt(clock.instant()));
        return waiting ? contest : Optional.empty();
    }
}
