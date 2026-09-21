package com.uxplima.plots.domain.contest;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * A build that won something, kept for good.
 *
 * <p>The point of it is what it is not. It is not the plot: the plot will be reset, sold, abandoned or
 * given to somebody else, and none of that reaches this. It is not one of the plot's snapshots either,
 * because those are capped and the cap drops the oldest, which on a plot that keeps being built on is
 * exactly the one worth keeping.
 *
 * <p>So this is its own row and its own file, keyed by the contest and the place rather than by the plot.
 * A plot that no longer exists still has a winning build behind it, and that is the whole idea.
 *
 * <p>The builders are remembered by id and the plot is remembered as it was. A name changes; the row
 * carries the contest's name and the team's name as they were on the day, because a hall of fame that
 * renamed last year's contest when the file was edited would be a hall of fame nobody trusts.
 *
 * @param file what the block data is called on disk, which is the only handle anything has on it
 */
@NullMarked
public record ArchivedBuild(
        String contest,
        String contestName,
        int place,
        PlotId plot,
        Set<UUID> builders,
        @Nullable String teamName,
        double score,
        Instant archivedAt,
        String file) {

    public ArchivedBuild {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(contestName, "contestName");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(builders, "builders");
        Objects.requireNonNull(archivedAt, "archivedAt");
        Objects.requireNonNull(file, "file");
        if (place < 1) {
            throw new IllegalArgumentException("a build cannot be archived at place " + place);
        }
        if (builders.isEmpty()) {
            throw new IllegalArgumentException("a build with nobody behind it is not worth keeping");
        }
        if (file.isBlank()) {
            throw new IllegalArgumentException("an archived build with no file behind it is a row about nothing");
        }
        builders = Set.copyOf(new LinkedHashSet<>(builders));
    }

    /** What a hall of fame calls it: the team, or the one builder when there was no team. */
    public String namedBy(java.util.function.Function<UUID, String> names) {
        Objects.requireNonNull(names, "names");
        if (teamName != null && !teamName.isBlank()) {
            return teamName;
        }
        return builders.stream().map(names).sorted().findFirst().orElseThrow();
    }
}
