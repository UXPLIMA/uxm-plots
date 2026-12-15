package com.uxplima.plots.application;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.application.port.ContestVoteRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.EntryMode;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class EnterContest {

    @NullMarked
    public sealed interface Outcome {

        record Entered(ContestEntry entry) implements Outcome {}

        record Joined(ContestEntry entry) implements Outcome {}

        record Withdrawn(ContestEntry entry, boolean entryRemoved) implements Outcome {}

        record NoSuchContest(String named) implements Outcome {}

        record NotAccepting(ContestPhase phase) implements Outcome {}

        record TooLateToLeave(ContestPhase phase) implements Outcome {}

        record Full(int capacity) implements Outcome {}

        record AlreadyIn(ContestEntry entry) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotTheirs(Plot plot) implements Outcome {}

        record PlotAlreadyEntered(ContestEntry entry) implements Outcome {}

        record WrongMode(EntryMode mode) implements Outcome {}

        record NoInvitations(String contest) implements Outcome {}

        record NotIn(String contest) implements Outcome {}

        record Invited(ContestEntry entry, UUID invited) implements Outcome {}

        record TheyAreIn(UUID invited) implements Outcome {}

        record NotInvited(String contest) implements Outcome {}
    }

    private record Invitation(PlotId plot, UUID from) {}

    private final ContestEntryRepository entries;
    private final PlotRepository plots;

    private final ContestVoteRepository votes;

    private final Clock clock;

    private final Map<UUID, Map<String, Invitation>> invitations = new ConcurrentHashMap<>();

    public EnterContest(
            ContestEntryRepository entries, PlotRepository plots, ContestVoteRepository votes, Clock clock) {
        this.entries = Objects.requireNonNull(entries, "entries");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.votes = Objects.requireNonNull(votes, "votes");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Optional<Money> feeFor(ContestSpec contest) {
        Objects.requireNonNull(contest, "contest");
        return contest.fee();
    }

    public Outcome enter(UUID player, ContestSpec contest, @Nullable PlotId plot, @Nullable String teamName) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(contest, "contest");

        Instant now = clock.instant();
        ContestPhase phase = contest.phaseAt(now);
        if (!phase.acceptsEntries()) {
            return new Outcome.NotAccepting(phase);
        }
        Optional<ContestEntry> already = entries.entryOf(contest.id(), player);
        if (already.isPresent()) {
            return new Outcome.AlreadyIn(already.get());
        }
        if (contest.mode() == EntryMode.FRESH_PLOT) {
            return new Outcome.WrongMode(contest.mode());
        }
        if (plot == null) {
            return new Outcome.WrongMode(contest.mode());
        }
        Optional<Plot> held = plots.find(plot);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(plot);
        }
        if (!held.get().isOwner(player) && !held.get().may(player, TrustGrade.BUILD)) {
            return new Outcome.NotTheirs(held.get());
        }
        PlotId build = held.get().id();
        Optional<ContestEntry> onThePlot = entries.entryOn(build);
        if (onThePlot.isPresent()) {
            return new Outcome.PlotAlreadyEntered(onThePlot.get());
        }
        if (contest.hasCapacity() && entries.of(contest.id()).size() >= contest.capacity()) {
            return new Outcome.Full(contest.capacity());
        }
        ContestEntry entry = teamName == null
                ? ContestEntry.alone(contest.id(), build, player, now)
                : ContestEntry.team(contest.id(), build, Set.of(player), teamName, player, now);
        entries.save(entry);
        return new Outcome.Entered(entry);
    }

    public Outcome join(UUID player, ContestSpec contest, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");

        ContestPhase phase = contest.phaseAt(clock.instant());
        if (!phase.acceptsEntries()) {
            return new Outcome.NotAccepting(phase);
        }
        Optional<ContestEntry> already = entries.entryOf(contest.id(), player);
        if (already.isPresent()) {
            return new Outcome.AlreadyIn(already.get());
        }
        Optional<ContestEntry> entry =
                entries.entryOn(plots.find(plot).map(Plot::id).orElse(plot));
        if (entry.isEmpty() || !entry.get().contest().equals(contest.id())) {
            return new Outcome.NotIn(contest.id());
        }
        if (contest.mode() == EntryMode.FRESH_PLOT) {
            if (!invitedOnto(player, contest.id(), entry.get())) {
                return new Outcome.NotInvited(contest.id());
            }
        } else {
            Optional<Plot> held = plots.find(plot);
            if (held.isEmpty()) {
                return new Outcome.NotClaimed(plot);
            }
            if (!held.get().isOwner(player) && !held.get().may(player, TrustGrade.BUILD)) {
                return new Outcome.NotTheirs(held.get());
            }
        }
        ContestEntry joined = entry.get().with(player);
        entries.save(joined);
        forgetInvitation(player, contest.id());
        return new Outcome.Joined(joined);
    }

    public Outcome invite(UUID inviter, ContestSpec contest, UUID invited) {
        Objects.requireNonNull(inviter, "inviter");
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(invited, "invited");

        ContestPhase phase = contest.phaseAt(clock.instant());
        if (!phase.acceptsEntries()) {
            return new Outcome.NotAccepting(phase);
        }
        if (contest.mode() != EntryMode.FRESH_PLOT) {
            return new Outcome.NoInvitations(contest.id());
        }
        Optional<ContestEntry> theirs = entries.entryOf(contest.id(), inviter);
        if (theirs.isEmpty()) {
            return new Outcome.NotIn(contest.id());
        }
        if (entries.entryOf(contest.id(), invited).isPresent()) {
            return new Outcome.TheyAreIn(invited);
        }
        Invitation invitation = new Invitation(theirs.get().plot(), inviter);
        invitations.compute(invited, (key, held) -> {
            Map<String, Invitation> next = held == null ? new HashMap<>() : new HashMap<>(held);
            next.put(contest.id(), invitation);
            return Map.copyOf(next);
        });
        return new Outcome.Invited(theirs.get(), invited);
    }

    public Optional<PlotId> invitedTo(UUID player, String contest) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(contest, "contest");
        return Optional.ofNullable(invitations.getOrDefault(player, Map.of()).get(contest))
                .map(Invitation::plot);
    }

    private boolean invitedOnto(UUID player, String contest, ContestEntry entry) {
        Invitation invitation = invitations.getOrDefault(player, Map.of()).get(contest);
        return invitation != null && invitation.plot().equals(entry.plot()) && entry.isBuiltBy(invitation.from());
    }

    private void forgetInvitation(UUID player, String contest) {
        invitations.computeIfPresent(player, (key, held) -> {
            Map<String, Invitation> next = new HashMap<>(held);
            next.remove(contest);
            return next.isEmpty() ? null : Map.copyOf(next);
        });
    }

    public java.util.List<ContestEntry> entriesOf(String contest) {
        Objects.requireNonNull(contest, "contest");
        return entries.of(contest);
    }

    public Outcome withdraw(UUID player, ContestSpec contest) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(contest, "contest");

        ContestPhase phase = contest.phaseAt(clock.instant());
        if (!phase.acceptsEntries()) {
            return new Outcome.TooLateToLeave(phase);
        }
        Optional<ContestEntry> entry = entries.entryOf(contest.id(), player);
        if (entry.isEmpty()) {
            return new Outcome.NotIn(contest.id());
        }
        Optional<ContestEntry> left = entry.get().without(player);
        if (left.isEmpty()) {
            entries.remove(contest.id(), entry.get().plot());
            votes.forget(contest.id(), entry.get().plot());
            return new Outcome.Withdrawn(entry.get(), true);
        }
        entries.save(left.get());
        return new Outcome.Withdrawn(left.get(), false);
    }
}
