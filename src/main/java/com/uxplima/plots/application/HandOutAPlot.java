package com.uxplima.plots.application;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.FreshPlots;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class HandOutAPlot {

    @NullMarked
    public sealed interface Outcome {

        record Given(ContestEntry entry) implements Outcome {}

        record WrongMode(EntryMode mode) implements Outcome {}

        record NotAccepting(ContestPhase phase) implements Outcome {}

        record AlreadyIn(ContestEntry entry) implements Outcome {}

        record NoGroundLeft(int size) implements Outcome {}
    }

    private final ContestEntryRepository entries;
    private final PlotRepository plots;
    private final Clock clock;

    public HandOutAPlot(ContestEntryRepository entries, PlotRepository plots, Clock clock) {
        this.entries = Objects.requireNonNull(entries, "entries");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Outcome give(UUID player, ContestSpec contest, @Nullable String teamName) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(contest, "contest");

        FreshPlots pool = contest.ground().orElse(null);
        if (contest.mode() != EntryMode.FRESH_PLOT || pool == null) {
            return new Outcome.WrongMode(contest.mode());
        }
        Instant now = clock.instant();
        ContestPhase phase = contest.phaseAt(now);
        if (!phase.acceptsEntries()) {
            return new Outcome.NotAccepting(phase);
        }
        Optional<ContestEntry> already = entries.entryOf(contest.id(), player);
        if (already.isPresent()) {
            return new Outcome.AlreadyIn(already.get());
        }
        Optional<PlotId> free = firstFree(contest, pool);
        if (free.isEmpty()) {
            return new Outcome.NoGroundLeft(contest.room());
        }
        ContestEntry entry = teamName == null
                ? ContestEntry.alone(contest.id(), free.get(), player, now)
                : ContestEntry.team(contest.id(), free.get(), Set.of(player), teamName, player, now);
        entries.save(entry);
        return new Outcome.Given(entry);
    }

    private Optional<PlotId> firstFree(ContestSpec contest, FreshPlots pool) {
        if (entries.of(contest.id()).size() >= contest.room()) {
            return Optional.empty();
        }
        for (PlotId plot : pool.all()) {
            if (entries.entryOn(plot).isEmpty() && plots.find(plot).isEmpty()) {
                return Optional.of(plot);
            }
        }
        return Optional.empty();
    }
}
