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

/**
 * Putting a build into a contest, and taking it out again.
 *
 * <p>Ownership is never touched. A team of four entering one plot leaves the plot exactly as owned as it
 * was, and when the contest closes nothing about the plot has changed. A plugin that entered a contest by
 * moving the plot would have to move it back, and the code that moves it back runs once a month and loses
 * somebody's build the first time it is wrong.
 *
 * <p>Nothing here charges anything. The fee is money and money moves on the thread the money lives on,
 * which is the caller's problem and not a rule's: this says whether the entry is allowed and the caller
 * takes the fee before it writes. The order is the same one a claim uses, and for the same reason.
 */
@NullMarked
public final class EnterContest {

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** The build is in. */
        record Entered(ContestEntry entry) implements Outcome {}

        /** They have joined somebody else's team. */
        record Joined(ContestEntry entry) implements Outcome {}

        /** They are out, and the entry may have gone with them. */
        record Withdrawn(ContestEntry entry, boolean entryRemoved) implements Outcome {}

        /** There is no contest by that name. */
        record NoSuchContest(String named) implements Outcome {}

        /** It is not taking entries right now, and this is where it is. */
        record NotAccepting(ContestPhase phase) implements Outcome {}

        /** It is past taking entries, so an entry can no longer leave it, and this is where it is. */
        record TooLateToLeave(ContestPhase phase) implements Outcome {}

        /** It is full. */
        record Full(int capacity) implements Outcome {}

        /** They are already in this contest, with this build. */
        record AlreadyIn(ContestEntry entry) implements Outcome {}

        /** Nobody owns the plot they named. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** They may not enter that plot: it is not theirs and they do not build on it. */
        record NotTheirs(Plot plot) implements Outcome {}

        /** That build is already entered, by somebody else. */
        record PlotAlreadyEntered(ContestEntry entry) implements Outcome {}

        /**
         * The contest is not entered the way they tried: a fresh-plot contest hands out its own plots, so a
         * plot cannot be named, and an own-plot contest is entered from the build, so one must be named.
         */
        record WrongMode(EntryMode mode) implements Outcome {}

        /**
         * Nobody is invited onto an own-plot entry. Whoever builds on the plot is on the team already and
         * joins from it; an invitation is how a fresh plot, which nobody holds yet, gets its team.
         */
        record NoInvitations(String contest) implements Outcome {}

        /** They are not in this contest, so there is nothing to withdraw and nobody to invite onto. */
        record NotIn(String contest) implements Outcome {}

        /** Somebody on the entry has asked them onto its team. */
        record Invited(ContestEntry entry, UUID invited) implements Outcome {}

        /** The one they asked is already in this contest, on some entry. */
        record TheyAreIn(UUID invited) implements Outcome {}

        /** Nobody on that entry has asked them, so the ground is not theirs to join. */
        record NotInvited(String contest) implements Outcome {}
    }

    /** Asked onto the team on one plot, by somebody who was building it at the time. */
    private record Invitation(PlotId plot, UUID from) {}

    private final ContestEntryRepository entries;
    private final PlotRepository plots;

    /**
     * What was scored on an entry, which does not outlive the entry.
     *
     * <p>Votes are keyed to the contest and the build, not to the entry row. So an entry withdrawn while
     * entries are still open leaves its scores behind, and the same builder entering the same plot again
     * an hour later inherits them. <b>The voters cannot undo it either:</b> the store still says they have
     * judged that build, so the vote tour never offers it to them again and the score it carries is one
     * nobody can now change. They were paid for the vote the first time as well.
     */
    private final ContestVoteRepository votes;

    private final Clock clock;

    /**
     * Who has been asked onto which team, by contest.
     *
     * <p>Requirement fifty says a team may enter, and on a contest that hands out its own ground nobody
     * could ever join one. A handed out plot is nobody's, so the question a join asks of the plot, may this
     * person build here, had no answer but the entry itself: you could join if you could build, and you
     * could build if you had joined. The gate cannot simply be opened, because every member of a team is
     * paid what the place pays and a stranger who waits for a good build and joins it is paid for it.
     *
     * <p>So on that ground the consent is asked of the people instead of the plot: somebody already on the
     * entry asks, and only the person asked may join. An own plot contest keeps the plot's own answer,
     * which is the owner's trust.
     *
     * <p>Held in memory, one invitation per player per contest, the latest winning. It is spent by the join
     * it opens, and it lapses on its own when entries close or when whoever sent it leaves the entry,
     * because both are asked at the join rather than remembered. A restart forgets them, which costs
     * somebody typing the invite again.
     */
    private final Map<UUID, Map<String, Invitation>> invitations = new ConcurrentHashMap<>();

    public EnterContest(
            ContestEntryRepository entries, PlotRepository plots, ContestVoteRepository votes, Clock clock) {
        this.entries = Objects.requireNonNull(entries, "entries");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.votes = Objects.requireNonNull(votes, "votes");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * What it would cost this player to enter, or nothing when it is free.
     *
     * <p>Asked before anything is written, so the caller can take the money and hand the answer back. A
     * contest nobody may enter costs nothing, because the refusal comes first.
     */
    public Optional<Money> feeFor(ContestSpec contest) {
        Objects.requireNonNull(contest, "contest");
        return contest.fee();
    }

    /**
     * Enter a build.
     *
     * @param plot the build, which a contest handing out its own plots does not take
     * @param teamName what the team is called, or null when one person is entering
     */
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
            // The contest hands out the land, so naming one would be naming somebody else's. Whoever fits
            // a player with a fresh plot enters them with it and does not come through here.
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
        // The build, not the square they stand on. A merged build answers every square with its root, and
        // an entry written on one square left the rest of the build unfrozen while people voted on it, and
        // let somebody trusted on another square enter the same build a second time.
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

    /**
     * Join a team that is already entered.
     *
     * <p>The person joining has to be able to build on the plot, which is the same question the plot
     * already answers. A team is who is being paid, and somebody who cannot put a block down is not
     * building it. On ground the contest handed out the plot is nobody's and cannot answer, so there the
     * person joining has to have been asked by somebody on the entry: see {@link #invite}.
     */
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
        // Whichever square of a merged build they stand on, the entry is written on its root.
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

    /**
     * Ask somebody onto your team, on a contest that hands out its own ground.
     *
     * <p>An own plot contest refuses it, because there the plot already answers who may build on it and a
     * second answer would be one that disagreed with the owner. Asking again replaces the earlier
     * invitation, so the latest team to ask is the one the player joins.
     */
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

    /**
     * The plot somebody has been asked onto in one contest, so a join need not be typed standing on it.
     *
     * <p>Handed out ground is wherever the pool put it, and asking a player to walk there before they may
     * join is asking them to find a plot they have never seen.
     */
    public Optional<PlotId> invitedTo(UUID player, String contest) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(contest, "contest");
        return Optional.ofNullable(invitations.getOrDefault(player, Map.of()).get(contest))
                .map(Invitation::plot);
    }

    /** Whether an invitation onto this entry holds, from somebody still building it. */
    private boolean invitedOnto(UUID player, String contest, ContestEntry entry) {
        Invitation invitation = invitations.getOrDefault(player, Map.of()).get(contest);
        return invitation != null && invitation.plot().equals(entry.plot()) && entry.isBuiltBy(invitation.from());
    }

    /** Spend an invitation, leaving the player's others where they were. */
    private void forgetInvitation(UUID player, String contest) {
        invitations.computeIfPresent(player, (key, held) -> {
            Map<String, Invitation> next = new HashMap<>(held);
            next.remove(contest);
            return next.isEmpty() ? null : Map.copyOf(next);
        });
    }

    /** Everything entered in one contest, oldest first, which is what a list command draws. */
    public java.util.List<ContestEntry> entriesOf(String contest) {
        Objects.requireNonNull(contest, "contest");
        return entries.of(contest);
    }

    /**
     * Take somebody out of a contest.
     *
     * <p>Only while it is still taking entries. Withdrawing during judging would take a build out from
     * under the people voting on it, and withdrawing after it closes would rewrite a result.
     */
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
            // The last builder is out, so the entry goes and its scores go with it. A team that still has
            // somebody in it keeps both: the build is still entered and what people thought of it stands.
            entries.remove(contest.id(), entry.get().plot());
            votes.forget(contest.id(), entry.get().plot());
            return new Outcome.Withdrawn(entry.get(), true);
        }
        entries.save(left.get());
        return new Outcome.Withdrawn(left.get(), false);
    }
}
