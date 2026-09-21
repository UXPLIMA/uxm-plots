package com.uxplima.plots.domain.contest;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.Nullable;

/**
 * How a contest ended, written once and never again.
 *
 * <p>This is the only piece of a contest that is stored rather than worked out. Everything else, the phase,
 * the score, the standing, is read off the clock and the votes because a stored copy would go stale. A
 * result cannot: judging is closed, the votes cannot change, and what happened is now a fact.
 *
 * <p>It is also what makes settling a contest happen exactly once. A contest in its closed phase with no
 * result is one that owes its ladder a payout; one with a result has been paid. That question survives a
 * restart, a crash halfway through and an operator reloading the file, and it needs no flag anywhere.
 *
 * <p>It outlives the file and the plot. An operator who deletes the contest file next month has not deleted
 * who won it, and a winner who sells their plot has not sold the honour.
 *
 * @param contest which contest
 * @param place where this entry came, counting from one
 * @param plot which build
 * @param builders everybody who was behind it
 * @param teamName what the team was called, or null when one person entered
 * @param score what it scored, kept because the votes that made it may be cleaned up one day
 * @param votes how many opinions it was
 * @param closedAt when judging closed
 */
public record ContestResult(
        String contest,
        int place,
        PlotId plot,
        Set<UUID> builders,
        @Nullable String teamName,
        double score,
        int votes,
        Instant closedAt) {

    public ContestResult {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(builders, "builders");
        Objects.requireNonNull(closedAt, "closedAt");
        if (place < 1) {
            throw new IllegalArgumentException("a result cannot be place " + place);
        }
        if (builders.isEmpty()) {
            throw new IllegalArgumentException("a result with nobody behind it is not a result");
        }
        builders = Set.copyOf(builders);
    }

    /** What the team was called, when it was a team. */
    public Optional<String> team() {
        return Optional.ofNullable(teamName);
    }

    /** Whether this is the one the plot wears afterwards, which is the top place alone. */
    public boolean isWinner() {
        return place == 1;
    }

    /** The result of one entry, taken from where it came in the standing. */
    public static ContestResult of(
            String contest, int place, ContestEntry entry, double score, int votes, Instant when) {
        Objects.requireNonNull(entry, "entry");
        return new ContestResult(
                contest, place, entry.plot(), entry.builders(), entry.team().orElse(null), score, votes, when);
    }

    /** Everybody who is owed something for this place, which is a team member by member. */
    public List<UUID> paid() {
        return List.copyOf(builders);
    }
}
