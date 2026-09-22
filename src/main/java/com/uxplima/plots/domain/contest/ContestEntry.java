package com.uxplima.plots.domain.contest;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.Nullable;

/**
 * One build entered into one contest.
 *
 * <p>An entry is not a plot and it is not an owner. It is a claim that this build, by these people, is in
 * this contest, and it says nothing about who owns the land: a team of four entering one plot leaves the
 * plot exactly as owned as it was, and the day the contest closes nothing about the plot has changed.
 *
 * <p>That separation is the whole of requirement 50. A plugin that entered a contest by handing the plot to
 * a team would have to hand it back afterwards, and the code that hands it back is the code that runs once
 * a month and loses somebody's build the first time it is wrong.
 *
 * <p>A team lives for this contest only. There is no team elsewhere in this plugin and there should not be:
 * a team that outlived its contest would be a second membership list beside the plot's own, with its own
 * way of going stale.
 *
 * @param contest which contest
 * @param plot which build
 * @param builders everybody entering it, which is one person or a team
 * @param teamName what the team is called, or null when one person entered
 * @param enteredAt when they entered, which decides ties and orders the list
 */
public record ContestEntry(
        String contest,
        PlotId plot,
        Set<UUID> builders,
        @Nullable String teamName,
        @Nullable UUID entrant,
        Instant enteredAt) {

    /** The longest a team name may be, which is what fits beside a place on a result line. */
    public static final int MAX_TEAM_NAME = 32;

    public ContestEntry {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(builders, "builders");
        Objects.requireNonNull(enteredAt, "enteredAt");
        if (builders.isEmpty()) {
            throw new IllegalArgumentException("an entry with nobody behind it is not an entry");
        }
        if (teamName != null && (teamName.isBlank() || teamName.length() > MAX_TEAM_NAME)) {
            throw new IllegalArgumentException("a team name is between one and " + MAX_TEAM_NAME + " characters");
        }
        builders = Set.copyOf(builders);
    }

    /** One person entering a plot they build on. */
    public static ContestEntry alone(String contest, PlotId plot, UUID builder, Instant when) {
        return new ContestEntry(contest, plot, Set.of(builder), null, builder, when);
    }

    /**
     * A team entering one build. Every member builds on it and every member is paid.
     *
     * <p>The entrant is whoever put it in, which is the one of them a set cannot remember. A team is a
     * set of builders and a set has no first, so the question the end of a contest asks, which of them
     * keeps the plot it handed out, had nothing to read: it was answered by whichever id sorted first,
     * which is stable across a restart and means nothing at all to the four people who built the thing.
     *
     * @param entrant whoever entered it, which is null only on a row written before this was kept
     */
    public static ContestEntry team(
            String contest, PlotId plot, Set<UUID> builders, String name, @Nullable UUID entrant, Instant when) {
        return new ContestEntry(contest, plot, builders, name, entrant, when);
    }

    /**
     * Whoever entered it, when that is known and is still behind it.
     *
     * <p>Empty when they have left the team, because somebody who took themselves out of a contest is not
     * somebody to hand a plot to, and empty on an entry written before the entrant was kept.
     */
    public Optional<UUID> enteredBy() {
        return Optional.ofNullable(entrant).filter(builders::contains);
    }

    /** What the team is called, when this is a team. */
    public Optional<String> team() {
        return Optional.ofNullable(teamName);
    }

    public boolean isTeam() {
        return teamName != null;
    }

    /** Whether {@code player} is behind this entry, which is what stops them judging it. */
    public boolean isBuiltBy(UUID player) {
        Objects.requireNonNull(player, "player");
        return builders.contains(player);
    }

    /** The same entry with one more person on it. */
    public ContestEntry with(UUID builder) {
        Objects.requireNonNull(builder, "builder");
        if (builders.contains(builder)) {
            return this;
        }
        Set<UUID> joined = new LinkedHashSet<>(builders);
        joined.add(builder);
        return new ContestEntry(contest, plot, joined, teamName, entrant, enteredAt);
    }

    /**
     * The same entry without one person.
     *
     * <p>Empty when the last of them leaves, because an entry with nobody behind it is not an entry and
     * this type refuses to be one. Whoever holds the entries takes it out of the list.
     */
    public Optional<ContestEntry> without(UUID builder) {
        Objects.requireNonNull(builder, "builder");
        if (!builders.contains(builder)) {
            return Optional.of(this);
        }
        Set<UUID> left = new LinkedHashSet<>(builders);
        left.remove(builder);
        return left.isEmpty()
                ? Optional.empty()
                : Optional.of(new ContestEntry(contest, plot, left, teamName, entrant, enteredAt));
    }
}
