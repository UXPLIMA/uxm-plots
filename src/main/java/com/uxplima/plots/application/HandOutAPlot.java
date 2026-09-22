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

/**
 * Giving an entrant the same square of grass as everybody else.
 *
 * <p>This is the other half of {@link EnterContest}: the same three refusals, and then a plot out of the
 * contest's own pool instead of one the entrant named.
 *
 * <p>**Nothing is claimed.** The entry is what lets them build, and it ends when the contest ends. A
 * hand-out that wrote a claim would be a plugin lending somebody a plot and then having to take it back,
 * and the code that takes it back runs once a month and loses somebody's build the first time it is wrong.
 * It would also cost the entrant a plot off their limit for the fortnight, which means the people who build
 * most on a server are the people who cannot enter its contests.
 *
 * <p>Which plot they get is the first one in the pool that is free. In order, because entrants who sign up
 * together end up next to each other, and because a pool handed out in a shuffled order leaves gaps that
 * read as somebody having dropped out.
 */
@NullMarked
public final class HandOutAPlot {

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** They have their plot, and this is the entry that says so. */
        record Given(ContestEntry entry) implements Outcome {}

        /** This contest does not hand out ground. */
        record WrongMode(EntryMode mode) implements Outcome {}

        /** It is not taking entries right now, and this is where it is. */
        record NotAccepting(ContestPhase phase) implements Outcome {}

        /** They are already in. */
        record AlreadyIn(ContestEntry entry) implements Outcome {}

        /** Every plot in the pool has been handed out. */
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

    /**
     * Enter somebody with a plot out of the contest's own pool.
     *
     * @param teamName what the team is called, or null when one person is entering
     */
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

    /**
     * The first plot in the pool nobody is using.
     *
     * <p>Two questions, and both have to be asked. Nobody is entered on it, which is the usual one; and
     * nobody owns it, which catches a pool the operator drew over ground somebody had already claimed. The
     * second is the one that matters: handing somebody a plot with a house on it would have them build over
     * it, and the house is gone by the time anybody notices.
     *
     * <p>The capacity is honoured here as well, so a file that asks for nine entries out of thirty six
     * plots hands out nine.
     */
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
