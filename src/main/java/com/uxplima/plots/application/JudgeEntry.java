package com.uxplima.plots.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;

import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.application.port.ContestVoteRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Stars;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestScore;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.ContestVote;
import org.jspecify.annotations.NullMarked;

/**
 * Judging an entry, and the defences that make the result mean something.
 *
 * <p>Five of them, and every one exists because a contest without it is won by something other than the
 * build. Nobody judges an entry they built, which is the one every competitor leaves open and the reason
 * their contests are won by whoever entered with three accounts. Nobody judges before judging opens or
 * after it closes. Nobody judges an entry they have not stood inside for the contest's own dwell time,
 * which is longer than the everyday rating's because this decides who gets paid. One vote per person per
 * entry, changeable until judging closes. And only a judge scores by category.
 *
 * <p><b>And a sixth, which is requirement fifty four's other side.</b> Judging is public, jury, or a
 * weighted mix, and a contest that gives the public no share of it is a contest the public cannot vote
 * in. That vote used to be taken: stored, answered with a score, counted towards the vote reward, and
 * then left out of the reckoning, because the share it would have been weighed by is nothing. The voter
 * is told it counted and the only way anybody ever finds out is by comparing a standing against what
 * they thought they had said.
 *
 * <p>The same sentence read the other way is why a judge on a contest with no jury is simply a player.
 * The node says who may judge; a contest that asked for no jury asked nobody to judge it, and filing
 * their vote as a jury vote would drop it into the same hole.
 *
 * <p>The tour asks the same object. A tour that decided for itself which entries to offer would be a second
 * opinion about who may judge what, and the copy that drifts is the one nobody reads.
 */
@NullMarked
public final class JudgeEntry {

    /** How long somebody has stood inside a plot, which only the server can answer. */
    @FunctionalInterface
    public interface Dwell {
        Duration of(UUID player, PlotId plot);
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** The vote is in, and this is what the entry now scores. */
        record Judged(ContestEntry entry, ContestScore score, boolean changed) implements Outcome {}

        /** There is no such entry in this contest. */
        record NoSuchEntry(PlotId plot) implements Outcome {}

        /** The contest is not being judged right now, and this is where it is. */
        record NotJudging(ContestPhase phase) implements Outcome {}

        /** They built it. */
        record TheirOwn(ContestEntry entry) implements Outcome {}

        /** They have not looked at it for long enough, and this is how much longer. */
        record LookLonger(Duration needed, Duration stood) implements Outcome {}

        /** They scored a category this contest does not have, or missed one it does. */
        record WrongCategories(List<String> wanted) implements Outcome {}

        /** Only a judge scores by category. */
        record NotAJudge() implements Outcome {}

        /**
         * This contest is decided by its jury alone, so a vote from anybody else counts for nothing.
         *
         * <p>Refused rather than taken. A vote that is stored, answered with a score and then left out of
         * the reckoning is worse than one that is turned away: the voter is told it counted, the vote
         * reward pays them for casting it, and the only way anybody finds out is by comparing a standing
         * against what they thought they had said.
         */
        record OnlyAJuryVotes() implements Outcome {}
    }

    private final ContestEntryRepository entries;
    private final ContestVoteRepository votes;
    private final Dwell dwell;
    private final BiFunction<UUID, ContestSpec, Boolean> isJudge;
    private final Clock clock;

    /**
     * The plots, so a vote asks who builds on the one it is about and not only who entered it.
     *
     * <p>Requirement sixty says a contest vote has the everyday rating's defences, and the everyday rating
     * refuses the owner and every trusted member of the plot. The vote asked only the entry's own team, so
     * the owner's friend on the trust list scored the entry, and so did the owner of a plot a member of it
     * had entered alone.
     */
    private final PlotRepository plots;

    /**
     * @param isJudge whether this player is on the contest's jury, which needs a permission node and so
     *     cannot be answered here. Whether the contest has a jury at all is asked here, because that is
     *     the contest's own file
     */
    public JudgeEntry(
            ContestEntryRepository entries,
            ContestVoteRepository votes,
            Dwell dwell,
            BiFunction<UUID, ContestSpec, Boolean> isJudge,
            Clock clock,
            PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.entries = Objects.requireNonNull(entries, "entries");
        this.votes = Objects.requireNonNull(votes, "votes");
        this.dwell = Objects.requireNonNull(dwell, "dwell");
        this.isJudge = Objects.requireNonNull(isJudge, "isJudge");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Score an entry.
     *
     * @param scores one number under {@link ContestVote#OVERALL}, or one per category for a judge
     */
    public Outcome judge(UUID voter, ContestSpec contest, PlotId plot, Map<String, Stars> scores) {
        Objects.requireNonNull(voter, "voter");
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(scores, "scores");

        Instant now = clock.instant();
        ContestPhase phase = contest.phaseAt(now);
        if (phase != ContestPhase.JUDGING) {
            return new Outcome.NotJudging(phase);
        }
        Optional<ContestEntry> held = entries.entryOn(plot);
        if (held.isEmpty() || !held.get().contest().equals(contest.id())) {
            return new Outcome.NoSuchEntry(plot);
        }
        ContestEntry entry = held.get();
        // Before everything else about the vote. A builder judging their own entry is the failure that
        // makes every other defence pointless, so it is the first question and not the last.
        if (entry.isBuiltBy(voter) || buildsOn(voter, plot)) {
            return new Outcome.TheirOwn(entry);
        }
        // A judge on a contest with no jury share is a player. Their vote counts publicly rather than
        // being filed as a jury vote and then left out of a reckoning that has no jury side to it: the
        // node says who may judge, and a contest that asked for no jury asked nobody to judge it.
        boolean judge = judges(voter, contest);
        if (!judge && !contest.judging().publicVotes()) {
            return new Outcome.OnlyAJuryVotes();
        }
        Optional<Outcome> wrong = checkCategories(contest, scores, judge);
        if (wrong.isPresent()) {
            return wrong.get();
        }
        Duration needed = contest.judging().mustHaveStoodFor();
        Duration stood = dwell.of(voter, plot);
        if (stood.compareTo(needed) < 0) {
            return new Outcome.LookLonger(needed, stood);
        }
        boolean changed = votes.by(contest.id(), plot, voter).isPresent();
        votes.save(new ContestVote(contest.id(), plot, voter, scores, now, judge));
        return new Outcome.Judged(entry, scoreOf(contest, plot), changed);
    }

    /**
     * What this voter has already said about this build, if anything.
     *
     * <p>For the scorecard to open on the numbers they gave rather than on nothing. A vote is changeable
     * until judging closes, and a window that opened blank would make changing one mean scoring every
     * category again from memory.
     */
    public Optional<ContestVote> voteOf(ContestSpec contest, PlotId plot, UUID voter) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(voter, "voter");
        return votes.by(contest.id(), plot, voter);
    }

    /** What an entry scores right now, worked out from its votes and never stored. */
    public ContestScore scoreOf(ContestSpec contest, PlotId plot) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        return ContestScore.of(votes.on(contest.id(), plot));
    }

    /**
     * The next entry this person should go and look at, or nothing when they have seen them all.
     *
     * <p>Never their own, which is asked of the entry itself rather than worked out here. The order is the
     * order they were entered, so a tour walked twice walks the same way and somebody who left halfway
     * through picks up where they were.
     */
    public Optional<ContestEntry> nextToJudge(UUID voter, ContestSpec contest) {
        return toJudge(voter, contest).stream().findFirst();
    }

    /**
     * Every entry this voter has left to judge, in the order the tour offers them: never their own, never one they
     * build on, never one they have judged.
     */
    public List<ContestEntry> toJudge(UUID voter, ContestSpec contest) {
        Objects.requireNonNull(voter, "voter");
        Objects.requireNonNull(contest, "contest");
        List<PlotId> judged = votes.judgedBy(contest.id(), voter);
        return entries.of(contest.id()).stream()
                .filter(entry ->
                        !entry.isBuiltBy(voter) && !buildsOn(voter, entry.plot()) && !judged.contains(entry.plot()))
                .toList();
    }

    /**
     * Whether this voter owns the plot or is trusted on it, whatever the entry's team says.
     *
     * <p>Ground a contest handed out is claimed by nobody, so there it is the team alone that answers.
     */
    private boolean buildsOn(UUID voter, PlotId plot) {
        return plots.find(plot)
                .map(held -> held.isOwner(voter) || held.isMember(voter))
                .orElse(false);
    }

    /** Every entry of a contest with what it scores, best first, which is what a result reads. */
    public List<Scored> standing(ContestSpec contest) {
        Objects.requireNonNull(contest, "contest");
        List<Scored> all = new ArrayList<>();
        for (ContestEntry entry : entries.of(contest.id())) {
            all.add(new Scored(entry, scoreOf(contest, entry.plot())));
        }
        all.sort((left, right) -> {
            int byScore = Double.compare(
                    right.score().rankedBy(contest.judging()), left.score().rankedBy(contest.judging()));
            if (byScore != 0) {
                return byScore;
            }
            // A tie goes to whoever entered first. Something has to decide it, and being early is the only
            // thing about two equal builds that is not arbitrary.
            return left.entry().enteredAt().compareTo(right.entry().enteredAt());
        });
        return List.copyOf(all);
    }

    /** One entry and what it scores. */
    public record Scored(ContestEntry entry, ContestScore score) {

        public Scored {
            Objects.requireNonNull(entry, "entry");
            Objects.requireNonNull(score, "score");
        }
    }

    /**
     * What this voter scores on this contest: every category for a judge on a contest that has them, and
     * the one overall number for everybody else.
     *
     * <p>The same rule {@link #judge} holds a vote to, so a scorecard drawn from it asks for exactly what
     * sending it will accept.
     */
    public List<String> scoredBy(UUID voter, ContestSpec contest) {
        Objects.requireNonNull(voter, "voter");
        Objects.requireNonNull(contest, "contest");
        List<String> categories = contest.judging().categories();
        return judges(voter, contest) && !categories.isEmpty() ? List.copyOf(categories) : List.of(ContestVote.OVERALL);
    }

    /** Whether this voter's score is a jury score: they are a judge, and this contest has a jury side. */
    private boolean judges(UUID voter, ContestSpec contest) {
        return Boolean.TRUE.equals(isJudge.apply(voter, contest))
                && contest.judging().juryVotes();
    }

    /**
     * Whether the scores name the right things.
     *
     * <p>A judge on a contest with categories scores all of them and nothing else. Everybody else scores
     * one number. A public voter who sent categories is refused rather than having them averaged, because
     * averaging would let anybody vote three times by naming three categories.
     */
    private Optional<Outcome> checkCategories(ContestSpec contest, Map<String, Stars> scores, boolean judge) {
        List<String> categories = contest.judging().categories();
        if (judge && !categories.isEmpty()) {
            Map<String, Stars> wanted = new LinkedHashMap<>(scores);
            wanted.keySet().retainAll(categories);
            if (wanted.size() != categories.size() || scores.size() != categories.size()) {
                return Optional.of(new Outcome.WrongCategories(categories));
            }
            return Optional.empty();
        }
        if (scores.size() != 1 || !scores.containsKey(ContestVote.OVERALL)) {
            return Optional.of(judge ? new Outcome.WrongCategories(categories) : new Outcome.NotAJudge());
        }
        return Optional.empty();
    }
}
